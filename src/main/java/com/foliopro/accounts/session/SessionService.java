package com.foliopro.accounts.session;

import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Starts, renews, lists and ends sessions. Ending a session also ends its refresh tokens. */
@Service
public class SessionService {
    private static final int MAXIMUM_ADMIN_LIST = 200;

    private final UserSessionRepository sessionRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    public SessionService(UserSessionRepository sessionRepository, RefreshTokenRepository refreshTokenRepository,
            Clock clock) {
        this.sessionRepository = sessionRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
    }

    @Transactional
    public UserSession startSession(Long accountId, Duration lifetime, ClientInfo client) {
        Instant now = clock.instant();
        return sessionRepository.save(new UserSession(UUID.randomUUID().toString(), accountId, now,
                now.plus(lifetime), client));
    }

    @Transactional
    public void renewSession(UserSession session, Duration lifetime, ClientInfo client) {
        Instant now = clock.instant();
        session.renew(now, now.plus(lifetime), client);
    }

    @Transactional(readOnly = true)
    public boolean isActive(String sessionId) {
        return sessionId != null && sessionRepository.findById(sessionId)
                .map(session -> session.isActiveAt(clock.instant())).orElse(false);
    }

    @Transactional(readOnly = true)
    public UserSession findSession(String sessionId) {
        return sessionRepository.findById(sessionId).orElse(null);
    }

    @Transactional
    public void endSession(UserSession session, String reason) {
        if (session.getEndedAt() == null) {
            Instant now = clock.instant();
            session.end(now, reason);
            refreshTokenRepository.revokeBySession(session.getId(), now);
        }
    }

    /** Ends every other session of an account, for example after a password change. @return how many were ended */
    @Transactional
    public int endOtherSessions(Long accountId, String keepSessionId, String reason) {
        List<UserSession> others = sessionRepository
                .findByAccountIdAndEndedAtIsNullAndExpiresAtAfterOrderByLastActiveAtDesc(accountId, clock.instant())
                .stream().filter(session -> !session.getId().equals(keepSessionId)).toList();
        others.forEach(session -> endSession(session, reason));
        return others.size();
    }

    @Transactional(readOnly = true)
    public List<SessionResponse> listSessions(Long accountId, String currentSessionId) {
        return sessionRepository
                .findByAccountIdAndEndedAtIsNullAndExpiresAtAfterOrderByLastActiveAtDesc(accountId, clock.instant())
                .stream().map(session -> SessionResponse.from(session, currentSessionId)).toList();
    }

    /** The admin's view: the most recently active sessions of everyone. */
    @Transactional(readOnly = true)
    public List<SessionResponse> listAllSessions() {
        return sessionRepository.findByEndedAtIsNullAndExpiresAtAfterOrderByLastActiveAtDesc(clock.instant(),
                PageRequest.of(0, MAXIMUM_ADMIN_LIST)).stream().map(session -> SessionResponse.from(session, null)).toList();
    }

    /**
     * Ends a session the caller names. A person can end only their own (404 for any other, so ids cannot be probed);
     * an admin passes null as the owner.
     *
     * @return the ended session, for the activity log
     */
    @Transactional
    public UserSession endSessionById(String sessionId, Long ownerAccountId, String reason) {
        UserSession session = sessionRepository.findById(sessionId)
                .filter(found -> ownerAccountId == null || found.getAccountId().equals(ownerAccountId))
                .filter(found -> found.getEndedAt() == null)
                .orElseThrow(() -> new ResourceNotFoundException("No such sign in"));
        endSession(session, reason);
        return session;
    }
}
