package com.foliopro.accounts.auth;

import com.foliopro.accounts.common.security.AuthProperties;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.common.security.Role;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.common.exception.InvalidCredentialsException;
import com.foliopro.accounts.common.exception.InvalidTokenException;
import com.foliopro.accounts.common.exception.TooManyAttemptsException;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.RefreshToken;
import com.foliopro.accounts.session.RefreshTokenRepository;
import com.foliopro.accounts.session.SessionService;
import com.foliopro.accounts.session.UserSession;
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
 * Sign in, renewing a sign in, and signing out. Every sign in is a session; every sign in, failure, block and sign out
 * is written to the activity log. A wrong email and a wrong password look the same to the caller, take about the same
 * time, and count against the same limit.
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
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final MeterRegistry meterRegistry;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();
    /** Checked when the email is unknown, so an unknown email takes as long as a wrong password. */
    private final String unknownAccountHash;

    public AuthService(AccountRepository accountRepository, RefreshTokenRepository refreshTokenRepository,
            TokenService tokenService, SessionService sessionService, ActivityRecorder activityRecorder,
            LoginAttemptLimiter loginAttemptLimiter, PasswordEncoder passwordEncoder, AuthProperties properties,
            MeterRegistry meterRegistry, Clock clock) {
        this.accountRepository = accountRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
        this.loginAttemptLimiter = loginAttemptLimiter;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
        this.unknownAccountHash = passwordEncoder.encode("no-account-" + System.nanoTime());
    }

    @Transactional
    public TokenResponse login(LoginRequest request, ClientInfo client) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Optional<Account> found = accountRepository.findByEmail(email);
        checkNotBlocked(email, found.map(Account::getId).orElse(null), client);
        String hash = found.map(Account::getPasswordHash).orElse(unknownAccountHash);
        boolean isPasswordRight = passwordEncoder.matches(request.password(), hash);
        boolean isUsable = found.isPresent() && ACTIVE.equals(found.get().getStatus())
                && USER_ROLE.equals(found.get().getRole());
        if (!isUsable || !isPasswordRight) {
            loginAttemptLimiter.recordFailure(email);
            countLogin("failed");
            activityRecorder.record(found.map(Account::getId).orElse(null), null, ActivityEvent.LOGIN_FAILED,
                    found.isEmpty() ? "Unknown email" : isPasswordRight ? "Not a person account" : "Wrong password",
                    client);
            throw new InvalidCredentialsException();
        }
        loginAttemptLimiter.recordSuccess(email);
        countLogin("success");
        return startSession(found.get(), client);
    }

    /** Admin sign in: an account with the role ADMIN, found by its username. */
    @Transactional
    public TokenResponse loginAdmin(AdminLoginRequest request, ClientInfo client) {
        String name = request.username().trim();
        String limitKey = ADMIN_LIMIT_KEY + name.toLowerCase(Locale.ROOT);
        Optional<Account> found = accountRepository.findByUsernameIgnoreCase(name)
                .filter(account -> ADMIN_ROLE.equals(account.getRole()) && ACTIVE.equals(account.getStatus()));
        checkNotBlocked(limitKey, found.map(Account::getId).orElse(null), client);
        String hash = found.map(Account::getPasswordHash).orElse(unknownAccountHash);
        boolean isPasswordRight = passwordEncoder.matches(request.password(), hash);
        if (found.isEmpty() || !isPasswordRight) {
            loginAttemptLimiter.recordFailure(limitKey);
            countLogin("admin_failed");
            activityRecorder.record(found.map(Account::getId).orElse(null), null, ActivityEvent.LOGIN_FAILED,
                    found.isEmpty() ? "Unknown admin" : "Wrong password", client);
            throw new InvalidCredentialsException();
        }
        loginAttemptLimiter.recordSuccess(limitKey);
        countLogin("admin_success");
        return startSession(found.get(), client);
    }

    /** Swaps a refresh token for a new pair; the old refresh token stops working. */
    @Transactional
    public TokenResponse refresh(RefreshRequest request, ClientInfo client) {
        Instant now = clock.instant();
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hashOf(request.refreshToken()))
                .filter(token -> token.isUsableAt(now))
                .orElseThrow(() -> {
                    countLogin("refresh_failed");
                    return new InvalidTokenException();
                });
        Account account = accountRepository.findById(stored.getAccountId())
                .filter(found -> ACTIVE.equals(found.getStatus())).orElseThrow(InvalidTokenException::new);
        UserSession session = stored.getSessionId() == null ? null : sessionService.findSession(stored.getSessionId());
        if (session != null && !session.isActiveAt(now)) {
            countLogin("refresh_failed");
            throw new InvalidTokenException();
        }
        stored.revoke(now);
        countLogin("refreshed");
        if (session == null) {
            // A token made before sessions existed: it becomes a session now.
            return startSession(account, client, false);
        }
        sessionService.renewSession(session, refreshLifetime(), client);
        return issueTokens(account, session);
    }

    /** Ends the session of a refresh token. Unknown or already ended tokens are ignored. */
    @Transactional
    public void logout(RefreshRequest request, ClientInfo client) {
        refreshTokenRepository.findByTokenHash(hashOf(request.refreshToken())).ifPresent(token -> {
            UserSession session = token.getSessionId() == null ? null : sessionService.findSession(token.getSessionId());
            if (session != null && session.getEndedAt() == null) {
                sessionService.endSession(session, "LOGOUT");
                activityRecorder.record(token.getAccountId(), session.getId(), ActivityEvent.LOGOUT, null, client);
                log.info("Signed out: accountId={}", token.getAccountId());
            } else if (token.getRevokedAt() == null) {
                token.revoke(clock.instant());
            }
        });
    }

    // ---- Sessions and tokens ----

    private void checkNotBlocked(String limitKey, Long accountId, ClientInfo client) {
        try {
            loginAttemptLimiter.checkAllowed(limitKey);
        } catch (TooManyAttemptsException exception) {
            countLogin("blocked");
            activityRecorder.record(accountId, null, ActivityEvent.LOGIN_BLOCKED, "Too many wrong passwords", client);
            throw exception;
        }
    }

    private TokenResponse startSession(Account account, ClientInfo client) {
        return startSession(account, client, true);
    }

    private TokenResponse startSession(Account account, ClientInfo client, boolean isNewSignIn) {
        UserSession session = sessionService.startSession(account.getId(), refreshLifetime(), client);
        if (isNewSignIn) {
            activityRecorder.record(account.getId(), session.getId(), ActivityEvent.LOGIN_SUCCESS, null, client);
            log.info("Signed in: accountId={} role={}", account.getId(), account.getRole());
        }
        return issueTokens(account, session);
    }

    private TokenResponse issueTokens(Account account, UserSession session) {
        Instant now = clock.instant();
        byte[] random = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(random);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        refreshTokenRepository.save(new RefreshToken(account.getId(), session.getId(), hashOf(refreshToken), now,
                now.plus(refreshLifetime())));
        Role role = Role.valueOf(account.getRole());
        String accessToken = tokenService.createAccessToken(new AuthenticatedUser(account.getId(), role, session.getId()));
        return new TokenResponse(accessToken, refreshToken, TOKEN_TYPE, tokenService.accessTokenLifetime().toSeconds(),
                role, account.getId(), account.isMustChangePassword());
    }

    private Duration refreshLifetime() {
        return Duration.ofDays(properties.refreshTokenDays());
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
