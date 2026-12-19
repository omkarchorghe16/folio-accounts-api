package com.foliopro.accounts.session;

import java.time.Instant;

/** A sign in as the person sees it. {@code current} is true for the one that asked. */
public record SessionResponse(String id, Long accountId, Instant createdAt, Instant lastActiveAt, Instant expiresAt,
        String ipAddress, String userAgent, boolean current) {

    static SessionResponse from(UserSession session, String currentSessionId) {
        return new SessionResponse(session.getId(), session.getAccountId(), session.getCreatedAt(),
                session.getLastActiveAt(), session.getExpiresAt(), session.getIpAddress(), session.getUserAgent(),
                session.getId().equals(currentSessionId));
    }
}
