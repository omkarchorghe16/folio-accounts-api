package com.foliopro.accounts.session;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginActivityRepository extends JpaRepository<LoginActivity, Long> {

    Page<LoginActivity> findByAccountId(Long accountId, Pageable pageable);

    long countByEventAndOccurredAtAfter(ActivityEvent event, java.time.Instant since);
}
