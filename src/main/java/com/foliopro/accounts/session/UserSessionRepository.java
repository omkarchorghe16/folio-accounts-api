package com.foliopro.accounts.session;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface UserSessionRepository extends JpaRepository<UserSession, String> {

    List<UserSession> findByAccountIdAndEndedAtIsNullAndExpiresAtAfterOrderByLastActiveAtDesc(Long accountId,
            Instant now);

    long countByEndedAtIsNullAndExpiresAtAfter(Instant now);

    List<UserSession> findByEndedAtIsNullAndExpiresAtAfterOrderByLastActiveAtDesc(Instant now, Pageable pageable);
}
