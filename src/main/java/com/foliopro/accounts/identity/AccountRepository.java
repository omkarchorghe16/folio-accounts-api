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

    /** Accounts whose email, first name, last name or full name contains the text (lower case), newest first through the pageable. */
    @Query("select a from Account a where lower(a.email) like :pattern or lower(a.firstName) like :pattern "
            + "or lower(a.lastName) like :pattern or lower(concat(a.firstName, ' ', a.lastName)) like :pattern")
    org.springframework.data.domain.Page<Account> search(@org.springframework.data.repository.query.Param("pattern") String pattern,
            org.springframework.data.domain.Pageable pageable);
}
