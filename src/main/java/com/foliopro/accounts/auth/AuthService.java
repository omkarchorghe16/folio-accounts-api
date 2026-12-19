package com.foliopro.accounts.auth;

import com.foliopro.accounts.account.Account;
import com.foliopro.accounts.account.AccountRepository;
import com.foliopro.accounts.common.exception.InvalidCredentialsException;
import com.foliopro.accounts.common.exception.InvalidTokenException;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * Sign in, renewing a sign in, and signing out. A wrong email and a wrong password look the same to the caller, take
 * about the same time, and count against the same limit.
 */
@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String LOGINS_METRIC = "accounts.logins";
    private static final String ADMIN_LIMIT_KEY = "admin:";
    private static final String ACTIVE = "ACTIVE";
    private static final String USER_ROLE = "USER";
    private static final String ADMIN_ROLE = "ADMIN";
    private static final String TOKEN_TYPE = "Bearer";
    private static final int REFRESH_TOKEN_BYTES = 32;

    private final AccountRepository accountRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenService tokenService;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final MeterRegistry meterRegistry;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    /** Checked when the email is unknown, so an unknown email takes as long as a wrong password. */
    private final String unknownAccountHash;

    public AuthService(AccountRepository accountRepository, RefreshTokenRepository refreshTokenRepository,
            TokenService tokenService, LoginAttemptLimiter loginAttemptLimiter, PasswordEncoder passwordEncoder,
            AuthProperties properties, MeterRegistry meterRegistry, Clock clock) {
        this.accountRepository = accountRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
        this.unknownAccountHash = passwordEncoder.encode("no-account-" + System.nanoTime());
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        loginAttemptLimiter.checkAllowed(email);
        Optional<Account> found = accountRepository.findByEmail(email);
        String hash = found.map(Account::getPasswordHash).orElse(unknownAccountHash);
        boolean isPasswordRight = passwordEncoder.matches(request.password(), hash);
        if (found.isEmpty() || !isPasswordRight || !ACTIVE.equals(found.get().getStatus())
                || !USER_ROLE.equals(found.get().getRole())) {
            loginAttemptLimiter.recordFailure(email);
            countLogin("failed");
            throw new InvalidCredentialsException();
        }
        loginAttemptLimiter.recordSuccess(email);
        countLogin("success");
        Account account = found.get();
        log.info("Signed in: accountId={}", account.getId());
        return issueTokens(account.getId());
    }

    /** Admin sign in: an account with the role ADMIN, found by its username. */
    @Transactional(readOnly = true)
    public TokenResponse loginAdmin(AdminLoginRequest request) {
        String limitKey = ADMIN_LIMIT_KEY + request.username().trim().toLowerCase(Locale.ROOT);
        loginAttemptLimiter.checkAllowed(limitKey);
        Optional<Account> found = accountRepository.findByUsernameIgnoreCase(request.username().trim())
                .filter(account -> ADMIN_ROLE.equals(account.getRole()) && ACTIVE.equals(account.getStatus()));
        String hash = found.map(Account::getPasswordHash).orElse(unknownAccountHash);
        boolean isPasswordRight = passwordEncoder.matches(request.password(), hash);
        if (found.isEmpty() || !isPasswordRight) {
            loginAttemptLimiter.recordFailure(limitKey);
            countLogin("admin_failed");
            throw new InvalidCredentialsException();
        }
        loginAttemptLimiter.recordSuccess(limitKey);
        countLogin("admin_success");
        log.info("Admin signed in");
        String accessToken = tokenService.createAccessToken(new AuthenticatedUser(null, Role.ADMIN));
        return new TokenResponse(accessToken, null, TOKEN_TYPE, tokenService.accessTokenLifetime().toSeconds(),
                Role.ADMIN, null);
    }

    /** Swaps a refresh token for a new pair; the old refresh token stops working. */
    @Transactional
    public TokenResponse refresh(RefreshRequest request) {
        Instant now = clock.instant();
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hashOf(request.refreshToken()))
                .filter(token -> token.isUsableAt(now))
                .orElseThrow(() -> {
                    countLogin("refresh_failed");
                    return new InvalidTokenException();
                });
        stored.revoke(now);
        countLogin("refreshed");
        return issueTokens(stored.getAccountId());
    }

    /** Ends the sign in of a refresh token. Unknown or already ended tokens are ignored. */
    @Transactional
    public void logout(RefreshRequest request) {
        refreshTokenRepository.findByTokenHash(hashOf(request.refreshToken()))
                .filter(token -> token.getRevokedAt() == null)
                .ifPresent(token -> token.revoke(clock.instant()));
    }

    // ---- Tokens ----

    private TokenResponse issueTokens(Long accountId) {
        Instant now = clock.instant();
        byte[] random = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(random);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        refreshTokenRepository.save(new RefreshToken(accountId, hashOf(refreshToken), now,
                now.plus(Duration.ofDays(properties.refreshTokenDays()))));
        String accessToken = tokenService.createAccessToken(new AuthenticatedUser(accountId, Role.USER));
        return new TokenResponse(accessToken, refreshToken, TOKEN_TYPE, tokenService.accessTokenLifetime().toSeconds(),
                Role.USER, accountId);
    }

    private static String hashOf(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private void countLogin(String outcome) {
        meterRegistry.counter(LOGINS_METRIC, "outcome", outcome).increment();
    }
}
