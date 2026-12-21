package com.foliopro.accounts.account;

import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.common.security.PasswordPolicy;
import com.foliopro.accounts.identity.RecoveryCodes;
import com.foliopro.accounts.common.exception.ForbiddenException;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/** A person's own profile: changing the details and the password, with every change written to the activity log. */
@Service
public class ProfileService {
    private static final Logger log = LoggerFactory.getLogger(ProfileService.class);
    private static final String PASSWORD_LIMIT_KEY = "password:";

    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final AccountDetailsService accountDetailsService;
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final LoginAttemptLimiter limiter;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public ProfileService(AccountRepository accountRepository, AccountService accountService,
            AccountDetailsService accountDetailsService, SessionService sessionService,
            ActivityRecorder activityRecorder, LoginAttemptLimiter limiter, PasswordEncoder passwordEncoder,
            Clock clock) {
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.accountDetailsService = accountDetailsService;
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
        this.limiter = limiter;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /** @throws InvalidRegistrationException when a rule is broken; the details name every field */
    @Transactional
    public AccountResponse updateProfile(Long accountId, String sessionId, ProfileUpdateRequest request,
            ClientInfo client) {
        Account account = findAccount(accountId);
        AccountDetailsService.Checked checked = accountDetailsService.check(request, Map.of());
        account.setFirstName(request.firstName().trim());
        account.setLastName(request.lastName().trim());
        accountDetailsService.apply(account, request, checked);
        account.touch(clock.instant());
        accountRepository.saveAndFlush(account);
        activityRecorder.record(accountId, sessionId, ActivityEvent.PROFILE_UPDATED, null, client);
        log.info("Profile updated: accountId={}", accountId);
        return accountService.describeAccount(account);
    }

    /**
     * Changes the password after checking the current one, and ends every other session of the account.
     *
     * @throws InvalidRegistrationException when the current password is wrong or the new one is too long
     */
    @Transactional
    public void changePassword(Long accountId, String sessionId, PasswordChangeRequest request, ClientInfo client) {
        String limitKey = PASSWORD_LIMIT_KEY + accountId;
        limiter.checkAllowed(limitKey);
        Account account = findAccount(accountId);
        Map<String, String> problems = new LinkedHashMap<>();
        PasswordPolicy.problemWith(request.newPassword(), account.getEmail(), account.getFirstName(), account.getLastName())
                .ifPresent(problem -> problems.put("newPassword", problem));
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            problems.put("currentPassword", "The current password is not correct");
            limiter.recordFailure(limitKey);
            activityRecorder.record(accountId, sessionId, ActivityEvent.PASSWORD_CHANGE_FAILED,
                    "Wrong current password", client);
        } else if (request.currentPassword().equals(request.newPassword())) {
            problems.put("newPassword", "Choose a password you have not used just now");
        }
        if (!problems.isEmpty()) {
            throw new InvalidRegistrationException(problems);
        }
        limiter.recordSuccess(limitKey);
        account.setPasswordHash(passwordEncoder.encode(request.newPassword()), clock.instant());
        int ended = sessionService.endOtherSessions(accountId, sessionId, "PASSWORD_CHANGE");
        activityRecorder.record(accountId, sessionId, ActivityEvent.PASSWORD_CHANGED,
                ended == 0 ? null : ended + " other sign-in(s) ended", client);
        log.info("Password changed: accountId={} otherSessionsEnded={}", accountId, ended);
    }

    /**
     * Makes a new recovery code (the old one stops working) after checking the password. The code is returned once; only its
     * hash is kept. Wrong passwords count against the same limit as a password change.
     *
     * @throws InvalidRegistrationException when the password is wrong (field currentPassword)
     * @throws ForbiddenException           for an admin account: admins get their password set by another admin
     */
    @Transactional
    public String createRecoveryCode(Long accountId, String sessionId, RecoveryCodeRequest request, ClientInfo client) {
        String limitKey = PASSWORD_LIMIT_KEY + accountId;
        limiter.checkAllowed(limitKey);
        Account account = findAccount(accountId);
        if (!"USER".equals(account.getRole())) {
            throw new ForbiddenException();
        }
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            limiter.recordFailure(limitKey);
            activityRecorder.record(accountId, sessionId, ActivityEvent.PASSWORD_CHANGE_FAILED,
                    "Wrong password when making a recovery code", client);
            throw new InvalidRegistrationException(Map.of("currentPassword", "The password is not correct"));
        }
        limiter.recordSuccess(limitKey);
        String code = RecoveryCodes.newCode();
        account.setRecoveryCodeHash(RecoveryCodes.hash(code), clock.instant());
        accountRepository.save(account);
        activityRecorder.record(accountId, sessionId, ActivityEvent.RECOVERY_CODE_CREATED, null, client);
        log.info("Recovery code made: accountId={}", accountId);
        return code;
    }

    /**
     * Deletes the caller's own account, softly: the status becomes DELETED and every sign in ends, but no data is erased.
     * Needs the password (wrong ones count against the same limit as a password change). The admin cannot be deleted.
     */
    @Transactional
    public void deleteAccount(Long accountId, String sessionId, AccountDeleteRequest request, ClientInfo client) {
        String limitKey = PASSWORD_LIMIT_KEY + accountId;
        limiter.checkAllowed(limitKey);
        Account account = findAccount(accountId);
        if (!"USER".equals(account.getRole())) {
            throw new ForbiddenException();
        }
        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            limiter.recordFailure(limitKey);
            activityRecorder.record(accountId, sessionId, ActivityEvent.PASSWORD_CHANGE_FAILED,
                    "Wrong password when deleting the account", client);
            throw new InvalidRegistrationException(Map.of("password", "The password is not correct"));
        }
        limiter.recordSuccess(limitKey);
        account.markDeleted(clock.instant());
        int ended = sessionService.endOtherSessions(accountId, null, "ACCOUNT_DELETED");
        activityRecorder.record(accountId, sessionId, ActivityEvent.ACCOUNT_DELETED,
                ended == 0 ? null : ended + " sign-in(s) ended", client);
        log.info("Account deleted (soft): accountId={} signInsEnded={}", accountId, ended);
    }

    private Account findAccount(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
    }
}
