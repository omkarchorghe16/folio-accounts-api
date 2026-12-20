package com.foliopro.accounts.recovery;

import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.mail.Email;
import com.foliopro.accounts.mail.EmailSender;
import com.foliopro.accounts.mail.MailProperties;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * "I forgot my password": an emailed one-time link that lets the person choose a new password. The answer to the request
 * never says whether the address has an account. The admin account cannot use it (its address is not a real mailbox; another
 * admin sets its password), and neither can a deleted account.
 */
@Service
public class PasswordRecoveryService {
    private static final Logger log = LoggerFactory.getLogger(PasswordRecoveryService.class);
    private static final String LIMIT_KEY = "forgot:";
    private static final Duration LINK_LIFETIME = Duration.ofMinutes(60);
    private static final Duration INVITE_LIFETIME = Duration.ofHours(24);
    private static final int MAXIMUM_PASSWORD_BYTES = 72;
    static final String EXPIRED = "This link has expired or was already used. Ask for a new one.";

    private final AccountRepository accountRepository;
    private final AccountTokenRepository tokenRepository;
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final LoginAttemptLimiter limiter;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;
    private final MailProperties mailProperties;
    private final Clock clock;

    public PasswordRecoveryService(AccountRepository accountRepository, AccountTokenRepository tokenRepository,
            SessionService sessionService, ActivityRecorder activityRecorder, LoginAttemptLimiter limiter,
            PasswordEncoder passwordEncoder, EmailSender emailSender, MailProperties mailProperties, Clock clock) {
        this.accountRepository = accountRepository;
        this.tokenRepository = tokenRepository;
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
        this.limiter = limiter;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.mailProperties = mailProperties;
        this.clock = clock;
    }

    /**
     * Emails a reset link when the address belongs to an active person's account, and does nothing otherwise. Every call
     * counts toward the per-address limit, so nobody can flood an inbox.
     *
     * @throws com.foliopro.accounts.common.exception.TooManyAttemptsException after too many requests for one address
     */
    @Transactional
    public void requestReset(String rawEmail, ClientInfo client) {
        String email = normalize(rawEmail);
        String limitKey = LIMIT_KEY + email;
        limiter.checkAllowed(limitKey);
        limiter.recordFailure(limitKey);
        Optional<Account> found = accountRepository.findByEmail(email)
                .filter(account -> "ACTIVE".equals(account.getStatus()) && "USER".equals(account.getRole()));
        if (found.isEmpty()) {
            log.info("Password reset asked for an address that cannot use it (unknown, deleted or admin)");
            return;
        }
        Account account = found.get();
        Instant now = clock.instant();
        tokenRepository.closeOpen(account.getId(), AccountToken.PASSWORD_RESET, now);
        String token = RecoveryTokens.newToken();
        tokenRepository.save(new AccountToken(account.getId(), AccountToken.PASSWORD_RESET, RecoveryTokens.hash(token),
                null, now, now.plus(LINK_LIFETIME)));
        activityRecorder.record(account.getId(), null, ActivityEvent.PASSWORD_RESET_REQUESTED, null, client);
        emailSender.send(new Email(account.getEmail(), "Reset your Folio Pro password",
                "Hello " + account.getFirstName() + ",\n\n"
                        + "Someone asked to reset the password of your Folio Pro account. To choose a new one, open this link "
                        + "within " + LINK_LIFETIME.toMinutes() + " minutes:\n\n"
                        + mailProperties.link("/reset-password?token=" + token) + "\n\n"
                        + "If it was not you, ignore this email: your password stays as it is.\n"));
        log.info("Password reset link sent: accountId={}", account.getId());
    }

    /**
     * Sets the new password, uses the link up, ends every sign-in of the account and lifts a sign-in lock.
     *
     * @throws InvalidRegistrationException when the link is unknown, used or expired (field token), or the password is too long
     */
    @Transactional
    public void resetPassword(String token, String newPassword, ClientInfo client) {
        Instant now = clock.instant();
        AccountToken found = tokenRepository.findByTokenHash(RecoveryTokens.hash(token))
                .filter(candidate -> isPasswordLink(candidate.getPurpose()) && candidate.isUsable(now))
                .orElseThrow(() -> new InvalidRegistrationException(Map.of("token", EXPIRED)));
        // A reset link is for a person's account; an invitation is for an admin's. Neither works for the other.
        String role = AccountToken.ADMIN_INVITE.equals(found.getPurpose()) ? "ADMIN" : "USER";
        Account account = accountRepository.findById(found.getAccountId())
                .filter(candidate -> "ACTIVE".equals(candidate.getStatus()) && role.equals(candidate.getRole()))
                .orElseThrow(() -> new InvalidRegistrationException(Map.of("token", EXPIRED)));
        if (newPassword.getBytes(StandardCharsets.UTF_8).length > MAXIMUM_PASSWORD_BYTES) {
            throw new InvalidRegistrationException(Map.of("newPassword", "Use at most " + MAXIMUM_PASSWORD_BYTES + " bytes"));
        }
        if (tokenRepository.consume(found.getId(), now) == 0) {
            throw new InvalidRegistrationException(Map.of("token", EXPIRED));
        }
        account.setPasswordHash(passwordEncoder.encode(newPassword), now);
        accountRepository.save(account);
        tokenRepository.closeOpen(account.getId(), found.getPurpose(), now);
        int ended = sessionService.endOtherSessions(account.getId(), null, "PASSWORD_RESET");
        limiter.recordSuccess(account.getEmail());
        activityRecorder.record(account.getId(), null, ActivityEvent.PASSWORD_RESET,
                ended == 0 ? null : ended + " sign-in(s) ended", client);
        emailSender.send(new Email(account.getEmail(), "Your Folio Pro password was changed",
                "Hello " + account.getFirstName() + ",\n\nThe password of your Folio Pro account was just changed with a reset "
                        + "link, and you were signed out everywhere. If it was not you, ask for a new reset link now and tell us.\n"));
        log.info("Password reset: accountId={} signInsEnded={}", account.getId(), ended);
    }

    /**
     * Emails a new admin their username and a link to choose their own password, valid 24 hours. No password is ever sent.
     * Asking again closes the earlier link.
     */
    @Transactional
    public void inviteAdmin(Account admin) {
        Instant now = clock.instant();
        tokenRepository.closeOpen(admin.getId(), AccountToken.ADMIN_INVITE, now);
        String token = RecoveryTokens.newToken();
        tokenRepository.save(new AccountToken(admin.getId(), AccountToken.ADMIN_INVITE, RecoveryTokens.hash(token), null,
                now, now.plus(INVITE_LIFETIME)));
        emailSender.send(new Email(admin.getEmail(), "You are now an admin of Folio Pro",
                "Hello " + admin.getFirstName() + ",\n\nYou were added as an admin of Folio Pro.\n\n"
                        + "Your username: " + admin.getUsername() + "\n\n"
                        + "Choose your password with this link within " + INVITE_LIFETIME.toHours() + " hours:\n\n"
                        + mailProperties.link("/reset-password?token=" + token) + "\n\n"
                        + "Then sign in on the Sign in page with your username (not your email) and that password.\n"));
        log.info("Admin invitation sent: accountId={}", admin.getId());
    }

    private static boolean isPasswordLink(String purpose) {
        return AccountToken.PASSWORD_RESET.equals(purpose) || AccountToken.ADMIN_INVITE.equals(purpose);
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
