package com.foliopro.accounts.admin.alert;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** The words for each alert rule of folio-pro-ui k8s/logging/prometheus.yaml. A new rule needs an entry here. */
enum AlertKind {
    SERVICE_DOWN("ServiceDown", "%s is down", "Open System status. If it stays down, start it again and read its log."),
    MANY_ERRORS("ManyErrors", "%s answers with many errors", "More than 5% of its calls failed. Search the logs for ERROR lines."),
    BACKUP_MISSING("BackupMissing", "No recent database backup",
            "The last good backup is more than 30 hours old. Run: bash scripts/backup-db.sh"),
    JOB_FAILED("JobFailed", "A scheduled job failed: %s", "Search the logs for the job's name, then run it again from Admin."),
    PROVIDER_FAILING("ProviderFailing", "%s keeps failing",
            "Calls to this provider are paused and tried again by themselves. Check its key and its limits if it goes on.");

    private final String rule;
    private final String title;
    private final String advice;

    AlertKind(String rule, String title, String advice) {
        this.rule = rule;
        this.title = title;
        this.advice = advice;
    }

    static Optional<AlertKind> of(String rule) {
        return Arrays.stream(values()).filter(kind -> kind.rule.equals(rule)).findFirst();
    }

    String title(String subject) {
        // Jobs are named like MUTUAL_FUND_LIST.
        return title.formatted(this == JOB_FAILED ? subject.replace('_', ' ').toLowerCase(Locale.ROOT) : subject);
    }

    String advice() {
        return advice;
    }
}
