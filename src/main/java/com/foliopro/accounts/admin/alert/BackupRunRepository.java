package com.foliopro.accounts.admin.alert;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BackupRunRepository extends JpaRepository<BackupRun, Long> {
    Optional<BackupRun> findFirstByOrderByFinishedAtDesc();
}
