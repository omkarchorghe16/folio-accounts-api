package com.foliopro.accounts.recovery;

import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import com.foliopro.accounts.mail.Email;
import com.foliopro.accounts.mail.EmailSender;
import com.foliopro.accounts.mail.MailProperties;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/**
 * Changing the email address: the person asks while signed in (and gives their password), a link goes to the NEW address,
 * and the address changes only when that link is opened, which proves they own it. The old address is told about both steps.
 */
@Service
public class EmailChangeService {
    private static final Logger log = LoggerFactory.getLogger(EmailChangeService.class);
    private static final String PASSWORD_LIMIT_KEY = "password:";
    private static final Duration LINK_LIFETIME = Duration.ofHours(24);
    static final String EXPIRED = "This link has expired or was already used. Ask for the change again from your profile.";

    private final AccountRepository accountRepository;
    private final AccountTokenRepository tokenRepository;
    private final ActivityRecorder activityRecorder;
    private final LoginAttemptLimiter limiter;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;
    private final MailProperties mailProperties;
    private final Clock clock;

    public EmailChangeService(AccountRepository accountRepository, AccountTokenRepository tokenRepository,
            ActivityRecorder activityRecorder, LoginAttemptLimiter limiter, PasswordEncoder passwordEncoder,
            EmailSender emailSender, MailProperties mailProperties, Clock clock) {
        this.accountRepository = accountRepository;
        this.tokenRepository = tokenRepository;
        this.activityRecorder = activityRecorder;
        this.limiter = limiter;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.mailProperties = mailProperties;
        this.clock = clock;
    }

    /**
     * Sends the confirmation link to the new address. A wrong password counts against the same limit as a password change.
     *
     * @throws InvalidRegistrationException when the password is wrong (field password) or the new address is the current one
     *                                      or belongs to an account (field newEmail)
     */
    @Transactional
    public void requestChange(Long accountId, String sessionId, EmailChangeRequest request, ClientInfo client) {
        String limitKey = PASSWORD_LIMIT_KEY + accountId;
        limiter.checkAllowed(limitKey);
        Account account = findAccount(accountId);
        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            limiter.recordFailure(limitKey);
            activityRecorder.record(accountId, sessionId, ActivityEvent.PASSWORD_CHANGE_FAILED,
                    "Wrong password when changing the email", client);
            throw new InvalidRegistrationException(Map.of("password", "The password is not correct"));
        }
        limiter.recordSuccess(limitKey);
        String newEmail = request.newEmail().trim().toLowerCase(Locale.ROOT);
        if (newEmail.equals(account.getEmail())) {
            throw new InvalidRegistrationException(Map.of("newEmail", "This is already your email address"));
        }
        if (accountRepository.existsByEmail(newEmail)) {
            throw new InvalidRegistrationException(Map.of("newEmail", "An account with this email already exists"));
        }
        Instant now = clock.instant();
        tokenRepository.closeOpen(accountId, AccountToken.EMAIL_CHANGE, now);
        String token = RecoveryTokens.newToken();
        tokenRepository.save(new AccountToken(accountId, AccountToken.EMAIL_CHANGE, RecoveryTokens.hash(token), newEmail,
                now, now.plus(LINK_LIFETIME)));
        activityRecorder.record(accountId, sessionId, ActivityEvent.EMAIL_CHANGE_REQUESTED, "To " + mask(newEmail), client);
        emailSender.send(new Email(newEmail, "Confirm your new Folio Pro email",
                "Hello " + account.getFirstName() + ",\n\nTo use this address for your Folio Pro account, open this link within "
                        + LINK_LIFETIME.toHours() + " hours:\n\n" + mailProperties.link("/confirm-email?token=" + token)
                        + "\n\nIf you did not ask for this, ignore this email: nothing changes.\n"));
        emailSender.send(new Email(account.getEmail(), "A new email was requested for your Folio Pro account",
                "Hello " + account.getFirstName() + ",\n\nSomeone signed in as you asked to change the email of your account to "
                        + mask(newEmail) + ". Nothing changes until that address confirms. If it was not you, change your "
                        + "password now.\n"));
        log.info("Email change requested: accountId={}", accountId);
    }

    /**
     * Makes the new address the account's, once, when its link is opened. No sign in is needed: the link is the proof.
     *
     * @return the address the account now uses
     * @throws InvalidRegistrationException when the link is unknown, used or expired, or the address was taken meanwhile
     */
    @Transactional
    public String confirm(String token, ClientInfo client) {
        Instant now = clock.instant();
        AccountToken found = tokenRepository.findByTokenHash(RecoveryTokens.hash(token))
                .filter(candidate -> AccountToken.EMAIL_CHANGE.equals(candidate.getPurpose()) && candidate.isUsable(now))
                .orElseThrow(() -> new InvalidRegistrationException(Map.of("token", EXPIRED)));
        Account account = accountRepository.findById(found.getAccountId())
                .filter(candidate -> "ACTIVE".equals(candidate.getStatus()))
                .orElseThrow(() -> new InvalidRegistrationException(Map.of("token", EXPIRED)));
        String newEmail = found.getNewEmail();
        if (accountRepository.existsByEmail(newEmail)) {
            throw new InvalidRegistrationException(Map.of("token", "That address now belongs to another account."));
        }
        if (tokenRepository.consume(found.getId(), now) == 0) {
            throw new InvalidRegistrationException(Map.of("token", EXPIRED));
        }
        String oldEmail = account.getEmail();
        account.setEmail(newEmail, now);
        try {
            accountRepository.saveAndFlush(account);
        } catch (DataIntegrityViolationException exception) {
            // Two accounts confirming the same address at the same moment: the database's unique key decides.
            throw new InvalidRegistrationException(Map.of("token", "That address now belongs to another account."));
        }
        tokenRepository.closeOpen(account.getId(), AccountToken.EMAIL_CHANGE, now);
        activityRecorder.record(account.getId(), null, ActivityEvent.EMAIL_CHANGED, "To " + mask(newEmail), client);
        emailSender.send(new Email(oldEmail, "Your Folio Pro email was changed",
                "Hello " + account.getFirstName() + ",\n\nThe email of your Folio Pro account is now " + mask(newEmail)
                        + ". If it was not you, change your password now.\n"));
        log.info("Email changed: accountId={}", account.getId());
        return newEmail;
    }

    /** "asha@example.com" as "a***@example.com", for a message that must not give the whole address away. */
    static String mask(String email) {
        int at = email.indexOf('@');
        return at <= 1 ? email : email.charAt(0) + "***" + email.substring(at);
    }

    private Account findAccount(Long accountId) {
        return accountRepository.findById(accountId).orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}
