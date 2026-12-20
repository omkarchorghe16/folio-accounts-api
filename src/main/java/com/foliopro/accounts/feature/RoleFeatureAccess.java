package com.foliopro.accounts.feature;

import com.foliopro.accounts.common.security.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.Instant;

/** Whether people of one role may open one page of the web app. */
@Entity
@Table(name = "role_feature_access")
@IdClass(RoleFeatureAccess.Key.class)
public class RoleFeatureAccess {

    /** The primary key: one row per role and page. */
    public record Key(Role role, String key) implements Serializable {
    }

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Role role;

    @Id
    @Column(name = "feature_key", length = 40)
    private String key;

    @Column(name = "is_enabled", nullable = false)
    private boolean isEnabled = true;

    @Column(name = "us_enabled", nullable = false)
    private boolean usEnabled = true;

    @Column(name = "india_enabled", nullable = false)
    private boolean indiaEnabled = true;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected RoleFeatureAccess() {
    }

    public RoleFeatureAccess(Role role, String key, boolean isEnabled, Instant now) {
        this.role = role;
        this.key = key;
        this.isEnabled = isEnabled;
        this.updatedAt = now;
    }

    public Role getRole() {
        return role;
    }

    public String getKey() {
        return key;
    }

    public boolean isEnabled() {
        return isEnabled;
    }

    public boolean isUsEnabled() {
        return usEnabled;
    }

    public boolean isIndiaEnabled() {
        return indiaEnabled;
    }

    public void setMarketEnabled(Market market, boolean enabled, Instant now) {
        if (market == Market.US) {
            this.usEnabled = enabled;
        } else {
            this.indiaEnabled = enabled;
        }
        this.updatedAt = now;
    }

    public void setEnabled(boolean enabled, Instant now) {
        this.isEnabled = enabled;
        this.updatedAt = now;
    }
}
