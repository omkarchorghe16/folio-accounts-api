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

/**
 * Whether users may open one page of a phone app, or see one website link there. Admins see every page on a phone, so their
 * switch in the row counts for website links only.
 */
@Entity
@Table(name = "mobile_feature_access")
@IdClass(MobileFeatureAccess.Key.class)
public class MobileFeatureAccess extends PageSwitches {

    /** The primary key: one row per app and page. */
    public record Key(Platform platform, String key) implements Serializable {
    }

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Platform platform;

    @Id
    @Column(name = "feature_key", length = 40)
    private String key;

    @Column(name = "admin_enabled", nullable = false)
    private boolean isAdminEnabled = true;

    protected MobileFeatureAccess() {
    }

    public MobileFeatureAccess(Platform platform, String key) {
        this.platform = platform;
        this.key = key;
    }

    public Platform getPlatform() {
        return platform;
    }

    @Override
    public String getKey() {
        return key;
    }

    @Override
    public boolean isEnabledFor(Role role) {
        return role == Role.ADMIN ? isAdminEnabled : super.isEnabledFor(role);
    }

    @Override
    public void setEnabledFor(Role role, boolean enabled, Instant now) {
        if (role == Role.ADMIN) {
            isAdminEnabled = enabled;
            markUpdated(now);
        } else {
            super.setEnabledFor(role, enabled, now);
        }
    }
}
