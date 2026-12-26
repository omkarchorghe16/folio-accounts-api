package com.foliopro.accounts.admin.alert;

import com.foliopro.accounts.admin.alert.AlertsResponse.Alert;
import com.foliopro.accounts.admin.alert.AlertsResponse.Backup;
import com.foliopro.accounts.admin.system.PrometheusQueries;
import com.foliopro.accounts.admin.system.PrometheusQueries.Series;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The alerts an admin sees. Prometheus checks the rules (folio-pro-ui k8s/logging/prometheus.yaml) and remembers when each was
 * firing; this service turns that memory into alerts with a start and an end, so it needs no job and no table of its own.
 * Only when an admin last looked is kept here.
 */
@Service
public class AlertService {
    private static final Logger log = LoggerFactory.getLogger(AlertService.class);
    private static final Duration HISTORY = Duration.ofDays(7);
    private static final Duration STEP = Duration.ofMinutes(1);
    /** A shorter break (a restart of Prometheus) does not make a second alert. */
    private static final Duration SAME_ALERT = Duration.ofMinutes(5);
    private static final String FIRING = "max_over_time(ALERTS{alertstate=\"firing\"}[1m])";

    private final PrometheusQueries prometheus;
    private final AlertViewRepository views;
    private final BackupRunRepository backups;
    private final Clock clock;

    public AlertService(PrometheusQueries prometheus, AlertViewRepository views, BackupRunRepository backups, Clock clock) {
        this.prometheus = prometheus;
        this.views = views;
        this.backups = backups;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AlertsResponse alerts(Long accountId) {
        Instant now = clock.instant();
        Backup backup = backups.findFirstByOrderByFinishedAtDesc().map(run -> new Backup(run.getFinishedAt(), run.getSizeBytes())).orElse(null);
        Instant seenAt = views.findById(accountId).map(AlertView::getSeenAt).orElse(Instant.EPOCH);
        List<Series> firing = firing(now);
        if (firing == null) {
            return new AlertsResponse(now, false, 0, backup, List.of());
        }
        List<Alert> alerts = new ArrayList<>();
        for (Series series : firing) {
            alerts.addAll(toAlerts(series, now, seenAt));
        }
        alerts.sort(Comparator.comparing((Alert alert) -> alert.endedAt() != null)
                .thenComparing(Alert::startedAt, Comparator.reverseOrder()));
        return new AlertsResponse(now, true, (int) alerts.stream().filter(Alert::unread).count(), backup, alerts);
    }

    /** Everything that has started by now is no longer new to this admin. */
    @Transactional
    public void markSeen(Long accountId) {
        views.save(new AlertView(accountId, nextMinute(clock.instant())));
    }

    /** null when Prometheus cannot be asked. */
    private List<Series> firing(Instant now) {
        if (!prometheus.isConfigured()) {
            return null;
        }
        Instant end = nextMinute(now);
        try {
            return prometheus.range(FIRING, end.minus(HISTORY), end, STEP);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception exception) {
            log.warn("Prometheus did not answer for the alerts: {}", exception.getClass().getSimpleName());
            return null;
        }
    }

    private static List<Alert> toAlerts(Series series, Instant now, Instant seenAt) {
        List<Alert> alerts = new ArrayList<>();
        Instant start = null;
        Instant last = null;
        for (Instant time : series.times()) {
            if (last != null && Duration.between(last, time).compareTo(SAME_ALERT) > 0) {
                alerts.add(toAlert(series.labels(), start, last, seenAt));
                start = null;
            }
            start = start == null ? time : start;
            last = time;
        }
        if (start != null) {
            boolean goingOn = Duration.between(last, now).compareTo(STEP) <= 0;
            alerts.add(toAlert(series.labels(), start, goingOn ? null : last, seenAt));
        }
        return alerts;
    }

    private static Alert toAlert(Map<String, String> labels, Instant start, Instant end, Instant seenAt) {
        String rule = labels.getOrDefault("alertname", "Alert");
        String subject = labels.get("subject");
        String shown = subject == null ? "A service" : subject;
        String title = AlertKind.of(rule).map(kind -> kind.title(shown)).orElse(rule);
        String advice = AlertKind.of(rule).map(AlertKind::advice).orElse("");
        return new Alert(rule, labels.getOrDefault("severity", "warning"), subject, title, advice, start, end, start.isAfter(seenAt));
    }

    private static Instant nextMinute(Instant time) {
        long minute = STEP.toSeconds();
        return Instant.ofEpochSecond(Math.ceilDiv(time.toEpochMilli(), minute * 1000) * minute);
    }
}
