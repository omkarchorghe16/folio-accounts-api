package com.foliopro.accounts.recovery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface AccountTokenRepository extends JpaRepository<AccountToken, Long> {

    Optional<AccountToken> findByTokenHash(String tokenHash);

    /** Uses the token once: 1 for the first caller, 0 when it was already used (two clicks at the same moment). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AccountToken t set t.usedAt = :now where t.id = :id and t.usedAt is null")
    int consume(@Param("id") Long id, @Param("now") Instant now);

    /** Closes the links of this kind not used yet, so only the newest one works. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AccountToken t set t.usedAt = :now where t.accountId = :accountId and t.purpose = :purpose and t.usedAt is null")
    int closeOpen(@Param("accountId") Long accountId, @Param("purpose") String purpose, @Param("now") Instant now);
}
