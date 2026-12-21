package com.foliopro.accounts.account;

import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import com.foliopro.accounts.identity.Account;
import com.foliopro.accounts.identity.AccountRepository;
import com.foliopro.accounts.session.ActivityEvent;
import com.foliopro.accounts.session.ActivityRecorder;
import com.foliopro.accounts.session.ClientInfo;
import com.foliopro.accounts.session.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** Lets an admin delete a person's account softly: the status becomes DELETED, every sign in ends and no data is erased. */
@Service
public class AccountDeletionService {
    private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);

    private final AccountRepository accountRepository;
    private final SessionService sessionService;
    private final ActivityRecorder activityRecorder;
    private final Clock clock;

    public AccountDeletionService(AccountRepository accountRepository, SessionService sessionService,
            ActivityRecorder activityRecorder, Clock clock) {
        this.accountRepository = accountRepository;
        this.sessionService = sessionService;
        this.activityRecorder = activityRecorder;
        this.clock = clock;
    }

    /** @throws ResourceNotFoundException for an id that is not an active person's account (admins cannot be deleted) */
    @Transactional
    public void deleteByAdmin(Long accountId, ClientInfo client) {
        Account account = accountRepository.findById(accountId)
                .filter(found -> "USER".equals(found.getRole()) && "ACTIVE".equals(found.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found"));
        account.markDeleted(clock.instant());
        int ended = sessionService.endOtherSessions(accountId, null, "ACCOUNT_DELETED");
        activityRecorder.record(accountId, null, ActivityEvent.ACCOUNT_DELETED,
                "Deleted by an admin" + (ended == 0 ? "" : ", " + ended + " sign-in(s) ended"), client);
        log.info("Account deleted by an admin (soft): accountId={} signInsEnded={}", account.getId(), ended);
    }
}
