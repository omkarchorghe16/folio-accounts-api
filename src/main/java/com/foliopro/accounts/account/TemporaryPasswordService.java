package com.foliopro.accounts.account;

import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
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

import java.security.SecureRandom;
import java.time.Clock;

/**
 * When a person has lost both the password and the recovery code, an admin gives them a temporary password. It is shown to the
 * admin once, to hand over; the person must choose their own at the next sign in. Every sign-in of the account ends.
 */
@Service
public class TemporaryPasswordService {
    private static final Logger log = LoggerFactory.getLogger(TemporaryPasswordService.class);
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final int LENGTH = 12;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String RECOVERIES_METRIC = "accounts.recoveries";

    private final AccountRepository accountRepository;
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final LoginAttemptLimiter limiter;
    private final PasswordEncoder passwordEncoder;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public TemporaryPasswordService(AccountRepository accountRepository, SessionService sessionService,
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
     * @return the temporary password, to hand to the person; only its hash is kept
     * @throws ResourceNotFoundException for an id that is not an active person's account (admins have their password set with
     *                                   PUT /api/v1/admin/admins/{id}/password)
     */
    @Transactional
    public String issueTemporaryPassword(Long accountId, ClientInfo client) {
        Account account = accountRepository.findById(accountId)
                .filter(found -> "USER".equals(found.getRole()) && "ACTIVE".equals(found.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        String password = newPassword();
        account.setTemporaryPasswordHash(passwordEncoder.encode(password), clock.instant());
        accountRepository.save(account);
        int ended = sessionService.endOtherSessions(accountId, null, "PASSWORD_RESET");
        limiter.recordSuccess(account.getEmail());
        activityRecorder.record(accountId, null, ActivityEvent.PASSWORD_RESET_BY_ADMIN,
                ended == 0 ? null : ended + " sign-in(s) ended", client);
        meterRegistry.counter(RECOVERIES_METRIC, "outcome", "temporary").increment();
        log.info("Temporary password issued by an admin: accountId={} signInsEnded={}", account.getId(), ended);
        return password;
    }

    /** 12 characters from letters and digits that do not look alike: two digits at two different places, the rest letters. */
    private static String newPassword() {
        char[] password = new char[LENGTH];
        for (int index = 0; index < LENGTH; index++) {
            password[index] = LETTERS.charAt(RANDOM.nextInt(LETTERS.length()));
        }
        int first = RANDOM.nextInt(LENGTH);
        int second = (first + 1 + RANDOM.nextInt(LENGTH - 1)) % LENGTH;
        password[first] = DIGITS.charAt(RANDOM.nextInt(DIGITS.length()));
        password[second] = DIGITS.charAt(RANDOM.nextInt(DIGITS.length()));
        return new String(password);
    }
}
