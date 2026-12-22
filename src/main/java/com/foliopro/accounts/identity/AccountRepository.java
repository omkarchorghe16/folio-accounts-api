package com.foliopro.accounts.identity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Account> findByUsernameIgnoreCase(String username);

    boolean existsByRole(String role);

    List<Account> findByRoleOrderByIdAsc(String role);

    /** Rows of status and count, for the system status page. */
    @Query("select a.status, count(a) from Account a group by a.status")
    List<Object[]> countByStatus();

    long countByCreatedAtAfter(Instant since);
}
