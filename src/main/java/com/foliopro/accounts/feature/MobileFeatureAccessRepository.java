package com.foliopro.accounts.feature;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MobileFeatureAccessRepository extends JpaRepository<MobileFeatureAccess, MobileFeatureAccess.Key> {

    List<MobileFeatureAccess> findByPlatform(Platform platform);
}
