package com.foliopro.accounts.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** One sign in on one device. It lasts until it is ended or its refresh tokens run out. */
@Entity
@Table(name = "sessions")
public class UserSession {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_active_at", nullable = false)
    private Instant lastActiveAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 300)
    private String userAgent;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "end_reason", length = 20)
    private String endReason;

    protected UserSession() {
    }

    public UserSession(String id, Long accountId, Instant now, Instant expiresAt, ClientInfo client) {
        this.id = id;
        this.accountId = accountId;
        this.createdAt = now;
        this.lastActiveAt = now;
        this.expiresAt = expiresAt;
        this.ipAddress = client.ipAddress();
        this.userAgent = client.userAgent();
    }

    public String getId() {
        return id;
    }

    public Long getAccountId() {
        return accountId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastActiveAt() {
        return lastActiveAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public boolean isActiveAt(Instant when) {
        return endedAt == null && expiresAt.isAfter(when);
    }

    /** The session was used again: its sign in was renewed. */
    public void renew(Instant now, Instant newExpiry, ClientInfo client) {
        this.lastActiveAt = now;
        this.expiresAt = newExpiry;
        this.ipAddress = client.ipAddress();
        this.userAgent = client.userAgent();
    }

    public void end(Instant now, String reason) {
        this.endedAt = now;
        this.endReason = reason;
    }
}
