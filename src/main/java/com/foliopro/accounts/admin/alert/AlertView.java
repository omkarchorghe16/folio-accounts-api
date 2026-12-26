package com.foliopro.accounts.admin.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** When an admin last looked at the alerts. */
@Entity
@Table(name = "alert_views")
public class AlertView {

    @Id
    @Column(name = "account_id")
    private Long accountId;

    @Column(name = "seen_at", nullable = false)
    private Instant seenAt;

    protected AlertView() {
    }

    public AlertView(Long accountId, Instant seenAt) {
        this.accountId = accountId;
        this.seenAt = seenAt;
    }

    public Instant getSeenAt() {
        return seenAt;
    }
}
