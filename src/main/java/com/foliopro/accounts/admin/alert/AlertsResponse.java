package com.foliopro.accounts.admin.alert;

import java.time.Instant;
import java.util.List;

/**
 * The alerts of the last seven days, the ones still going on first, then newest first.
 *
 * @param available  false when Prometheus is not set or does not answer, so "no alerts" is not mistaken for "all is well"
 * @param unread     how many started after this admin last opened the page
 * @param lastBackup the last good database backup; null when there is none
 */
public record AlertsResponse(Instant checkedAt, boolean available, int unread, Backup lastBackup, List<Alert> alerts) {

    /**
     * @param kind    the rule's name, such as ServiceDown
     * @param subject what it is about: a service, a job or a provider; null when the rule has none
     * @param endedAt null while it is going on
     */
    public record Alert(String kind, String severity, String subject, String title, String advice, Instant startedAt,
            Instant endedAt, boolean unread) {
    }

    public record Backup(Instant finishedAt, long sizeBytes) {
    }
}
