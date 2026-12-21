package com.foliopro.accounts.recovery;

import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.common.security.PasswordPolicy;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.identity.RecoveryCodes;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.SessionService;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * "I forgot my password" without email: the person gives their email and the recovery code they kept, and chooses a new
 * password. The code is used up and a new one is made. A wrong email and a wrong code look the same and count against the
 * same per-address limit as a wrong password, so the code cannot be guessed.
 */
@Service
public class RecoveryCodeResetService {
    private static final Logger log = LoggerFactory.getLogger(RecoveryCodeResetService.class);
    private static final String LIMIT_KEY = "code:";
    private static final String RECOVERIES_METRIC = "accounts.recoveries";
    static final String NOT_CORRECT = "The email or the recovery code is not correct";

    private final AccountRepository accountRepository;
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final LoginAttemptLimiter limiter;
    private final PasswordEncoder passwordEncoder;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public RecoveryCodeResetService(AccountRepository accountRepository, SessionService sessionService,
            ActivityRecorder activityRecorder, LoginAttemptLimiter limiter, PasswordEncoder passwordEncoder,
            MeterRegistry meterRegistry, Clock clock) {
        this.accountRepository = accountRepository;
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
        this.limiter = limiter;
        this.passwordEncoder = passwordEncoder;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    /**
     * Sets the new password, uses the code up, ends every sign-in of the account and lifts a sign-in lock.
     *
     * @return the new recovery code, shown to the person once
     * @throws InvalidRegistrationException         on the field recoveryCode when the email or the code is not right, and on
     *                                              newPassword when the password breaks a rule (the code is then kept)
     * @throws com.foliopro.accounts.common.exception.TooManyAttemptsException after too many wrong codes for one address
     */
    @Transactional
    public String resetPassword(ResetWithCodeRequest request, ClientInfo client) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String limitKey = LIMIT_KEY + email;
        limiter.checkAllowed(limitKey);
        Optional<Account> found = accountRepository.findByEmail(email)
                .filter(account -> "ACTIVE".equals(account.getStatus()) && "USER".equals(account.getRole()));
        // The code is hashed and compared even when there is no account, so both cases take the same time.
        boolean isCodeRight = RecoveryCodes.matches(request.recoveryCode(),
                found.map(Account::getRecoveryCodeHash).orElse(null));
        if (found.isEmpty() || !isCodeRight) {
            limiter.recordFailure(limitKey);
            countRecovery("failed");
            found.ifPresent(account -> activityRecorder.record(account.getId(), null,
                    ActivityEvent.PASSWORD_CHANGE_FAILED, "Wrong recovery code", client));
            throw new InvalidRegistrationException(Map.of("recoveryCode", NOT_CORRECT));
        }
        Account account = found.get();
        PasswordPolicy.problemWith(request.newPassword(), account.getEmail(), account.getFirstName(), account.getLastName())
                .ifPresent(problem -> {
                    throw new InvalidRegistrationException(Map.of("newPassword", problem));
                });
        Instant now = clock.instant();
        String newCode = RecoveryCodes.newCode();
        account.setPasswordHash(passwordEncoder.encode(request.newPassword()), now);
        account.setRecoveryCodeHash(RecoveryCodes.hash(newCode), now);
        accountRepository.save(account);
        int ended = sessionService.endOtherSessions(account.getId(), null, "PASSWORD_RESET");
        limiter.recordSuccess(limitKey);
        limiter.recordSuccess(email);
        activityRecorder.record(account.getId(), null, ActivityEvent.PASSWORD_RESET,
                "With the recovery code" + (ended == 0 ? "" : "; " + ended + " sign-in(s) ended"), client);
        countRecovery("reset");
        log.info("Password reset with the recovery code: accountId={} signInsEnded={}", account.getId(), ended);
        return newCode;
    }

    private void countRecovery(String outcome) {
        meterRegistry.counter(RECOVERIES_METRIC, "outcome", outcome).increment();
    }
}
