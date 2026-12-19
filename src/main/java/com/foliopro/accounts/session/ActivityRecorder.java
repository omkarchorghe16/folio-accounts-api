package com.foliopro.accounts.session;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Writes and reads the activity log. A line is saved in its own transaction, so a failed sign in (which rolls its own
 * transaction back) is still recorded.
 */
@Service
public class ActivityRecorder {
    private static final String ACTIVITY_METRIC = "accounts.activity";
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "occurredAt").and(Sort.by(Sort.Direction.DESC, "id"));

    private final LoginActivityRepository repository;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public ActivityRecorder(LoginActivityRepository repository, MeterRegistry meterRegistry, Clock clock) {
        this.repository = repository;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long accountId, String sessionId, ActivityEvent event, String detail, ClientInfo client) {
        repository.save(new LoginActivity(accountId, sessionId, event, detail, client, clock.instant()));
        meterRegistry.counter(ACTIVITY_METRIC, "event", event.name()).increment();
    }

    /** @param accountId null reads every account's activity (the admin's view) */
    @Transactional(readOnly = true)
    public ActivityPageResponse listActivity(Long accountId, int page, int size) {
        PageRequest request = PageRequest.of(page, size, NEWEST_FIRST);
        Page<LoginActivity> found = accountId == null ? repository.findAll(request)
                : repository.findByAccountId(accountId, request);
        return new ActivityPageResponse(found.getContent().stream().map(ActivityResponse::from).toList(), page, size,
                found.getTotalElements());
    }
}
