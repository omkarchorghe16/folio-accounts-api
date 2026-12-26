package com.foliopro.accounts.admin.alert;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/** The time of the last good backup as a metric (0 when there is none), for the BackupMissing rule in Prometheus. */
@Component
public class BackupMetrics {

    public BackupMetrics(BackupRunRepository repository, MeterRegistry registry) {
        Gauge.builder("folio.backup.last.success.timestamp", repository, BackupMetrics::lastSuccess)
                .baseUnit("seconds")
                .description("When the last good database backup finished")
                .register(registry);
    }

    private static double lastSuccess(BackupRunRepository repository) {
        return repository.findFirstByOrderByFinishedAtDesc().map(run -> (double) run.getFinishedAt().getEpochSecond()).orElse(0.0);
    }
}
