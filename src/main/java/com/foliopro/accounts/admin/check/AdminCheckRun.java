package com.foliopro.accounts.admin.check;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** The last run of one {@link AdminCheck}. No row means it was never run. */
@Entity
@Table(name = "admin_check_runs")
public class AdminCheckRun {

    /** The name of an {@link AdminCheck}. */
    @Id
    @Column(name = "check_name", length = 40)
    private String checkName;

    @Column(name = "last_run_at", nullable = false)
    private Instant lastRunAt;

    @Column(name = "last_run_ok", nullable = false)
    private boolean lastRunOk;

    protected AdminCheckRun() {
    }

    public AdminCheckRun(AdminCheck check, Instant lastRunAt, boolean lastRunOk) {
        this.checkName = check.name();
        this.lastRunAt = lastRunAt;
        this.lastRunOk = lastRunOk;
    }

    public String getCheckName() {
        return checkName;
    }

    public Instant getLastRunAt() {
        return lastRunAt;
    }

    public boolean isLastRunOk() {
        return lastRunOk;
    }
}
