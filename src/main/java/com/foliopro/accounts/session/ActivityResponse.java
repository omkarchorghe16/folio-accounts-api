package com.foliopro.accounts.session;

import java.time.Instant;

public record ActivityResponse(Long id, Long accountId, String sessionId, ActivityEvent event, String detail,
        String ipAddress, String userAgent, Instant occurredAt) {

    static ActivityResponse from(LoginActivity activity) {
        return new ActivityResponse(activity.getId(), activity.getAccountId(), activity.getSessionId(),
                activity.getEvent(), activity.getDetail(), activity.getIpAddress(), activity.getUserAgent(),
                activity.getOccurredAt());
    }
}
