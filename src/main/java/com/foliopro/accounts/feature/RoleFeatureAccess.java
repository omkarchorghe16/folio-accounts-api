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

/** Whether people of one role may open one page of the web app. */
@Entity
@Table(name = "role_feature_access")
@IdClass(RoleFeatureAccess.Key.class)
public class RoleFeatureAccess extends PageSwitches {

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

    protected RoleFeatureAccess() {
    }

    public RoleFeatureAccess(Role role, String key) {
        this.role = role;
        this.key = key;
    }

    public Role getRole() {
        return role;
    }

    @Override
    public String getKey() {
        return key;
    }
}
