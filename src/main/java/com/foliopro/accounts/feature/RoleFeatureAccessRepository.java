package com.foliopro.accounts.feature;

import com.foliopro.accounts.common.security.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoleFeatureAccessRepository extends JpaRepository<RoleFeatureAccess, RoleFeatureAccess.Key> {

    List<RoleFeatureAccess> findByRole(Role role);
}
