package com.foliopro.accounts.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One line of the activity log. Never holds a password, a token or an email. */
@Entity
@Table(name = "login_activity")
public class LoginActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id")
    private Long accountId;

    @Column(name = "session_id", length = 36)
    private String sessionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ActivityEvent event;

    @Column(length = 100)
    private String detail;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 300)
    private String userAgent;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected LoginActivity() {
    }

    public LoginActivity(Long accountId, String sessionId, ActivityEvent event, String detail, ClientInfo client,
            Instant occurredAt) {
        this.accountId = accountId;
        this.sessionId = sessionId;
        this.event = event;
        this.detail = detail;
        this.ipAddress = client.ipAddress();
        this.userAgent = client.userAgent();
        this.occurredAt = occurredAt;
    }

    public Long getId() {
        return id;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public ActivityEvent getEvent() {
        return event;
    }

    public String getDetail() {
        return detail;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
