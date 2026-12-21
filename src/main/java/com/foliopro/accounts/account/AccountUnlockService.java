package com.foliopro.accounts.account;

import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import com.foliopro.accounts.common.security.LoginAttemptLimiter;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lets an admin open a locked sign in at once (too many wrong passwords or recovery codes lock an email for the lock time).
 * It changes no password and ends no session.
 */
@Service
public class AccountUnlockService {
    private static final Logger log = LoggerFactory.getLogger(AccountUnlockService.class);

    private final AccountRepository accountRepository;
    private final LoginAttemptLimiter limiter;
    private final ActivityRecorder activityRecorder;
    private final MeterRegistry meterRegistry;

    public AccountUnlockService(AccountRepository accountRepository, LoginAttemptLimiter limiter,
            ActivityRecorder activityRecorder, MeterRegistry meterRegistry) {
        this.accountRepository = accountRepository;
        this.limiter = limiter;
        this.activityRecorder = activityRecorder;
        this.meterRegistry = meterRegistry;
    }

    /**
     * @return true when the account was locked, false when there was nothing to open
     * @throws ResourceNotFoundException for an id that is not an active person's account
     */
    @Transactional
    public boolean unlock(Long accountId, ClientInfo client) {
        Account account = accountRepository.findById(accountId)
                .filter(found -> "USER".equals(found.getRole()) && "ACTIVE".equals(found.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        boolean wasLocked = UnlockKeys.anyLocked(limiter, account);
        UnlockKeys.of(account).forEach(limiter::recordSuccess);
        activityRecorder.record(accountId, null, ActivityEvent.ACCOUNT_UNLOCKED, wasLocked ? "Was locked" : "Was not locked",
                client);
        meterRegistry.counter("accounts.recoveries", "outcome", "unlocked").increment();
        log.info("Account unlocked by an admin: accountId={} wasLocked={}", account.getId(), wasLocked);
        return wasLocked;
    }
}
