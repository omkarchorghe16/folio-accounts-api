package com.foliopro.accounts.admin.system;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** What the admin's system status page shows: the three services, how they perform, and what the accounts database holds. */
@Schema(description = "Health of the three services, their performance from Prometheus, and the accounts database in numbers")
public record SystemStatusResponse(Instant checkedAt, List<ServiceStatus> services, boolean prometheusAvailable, Usage usage) {

    /** One service: UP or DOWN from its health endpoint, how long the answer took, and (with Prometheus) its numbers. */
    public record ServiceStatus(String service, String purpose, String status, Long responseMillis, Metrics metrics) {
    }

    /** The last five minutes, from Prometheus. Any value is null when Prometheus does not have it. */
    public record Metrics(Double requestsPerSecond, Double serverErrorRatio, Double p95Millis, Double heapUsedMegabytes,
            Double heapMaxMegabytes, Double databaseConnectionsActive, Double databaseConnectionsMax, Double uptimeSeconds) {
    }

    /**
     * The accounts database in numbers: accounts by status, sessions open now and the sign-in activity of the last 24 hours.
     */
    public record Usage(Map<String, Long> accountsByStatus, long activeSessions, long signInsLast24Hours,
            long failedSignInsLast24Hours, long blockedSignInsLast24Hours, long registrationsLast24Hours) {
    }
}
