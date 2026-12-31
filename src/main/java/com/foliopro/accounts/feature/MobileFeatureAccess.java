package com.foliopro.accounts.feature;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;

/** Whether users may open one page of a phone app. Admins see every page there, so a row has no role. */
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
}
