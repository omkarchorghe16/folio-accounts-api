package com.foliopro.accounts.feature;

import com.foliopro.accounts.auth.Role;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Which pages of the web app each role may open, kept in the database so a change reaches every user of the role. */
@Service
public class FeatureService {

    private final FeatureFlagRepository pages;
    private final RoleFeatureAccessRepository access;

    public FeatureService(FeatureFlagRepository pages, RoleFeatureAccessRepository access) {
        this.pages = pages;
        this.access = access;
    }

    /** The pages as one role sees them. A page with no row for the role is on. */
    @Transactional(readOnly = true)
    public List<FeatureResponse> listFeatures(Role role) {
        Map<String, Boolean> byKey = access.findByRole(role).stream()
                .collect(Collectors.toMap(RoleFeatureAccess::getKey, RoleFeatureAccess::isEnabled));
        return pages.findAllByOrderBySortOrderAsc().stream()
                .map(page -> new FeatureResponse(page.getKey(), page.getLabel(), byKey.getOrDefault(page.getKey(), true)))
                .toList();
    }

    /** Every page with the access of every role, for the admin's matrix. */
    @Transactional(readOnly = true)
    public List<FeatureAccessResponse> listAccess() {
        Map<Role, Map<String, Boolean>> byRole = new EnumMap<>(Role.class);
        for (Role role : Role.values()) {
            byRole.put(role, access.findByRole(role).stream()
                    .collect(Collectors.toMap(RoleFeatureAccess::getKey, RoleFeatureAccess::isEnabled)));
        }
        return pages.findAllByOrderBySortOrderAsc().stream().map(page -> {
            Map<String, Boolean> perRole = new java.util.LinkedHashMap<>();
            for (Role role : Role.values()) {
                perRole.put(role.name(), byRole.get(role).getOrDefault(page.getKey(), true));
            }
            return new FeatureAccessResponse(page.getKey(), page.getLabel(), perRole);
        }).toList();
    }

    @Transactional
    public void setEnabled(String key, Role role, boolean enabled) {
        if (!pages.existsById(key)) {
            throw new ResourceNotFoundException("Unknown feature");
        }
        Instant now = Instant.now();
        access.findById(new RoleFeatureAccess.Key(role, key)).ifPresentOrElse(
                row -> row.setEnabled(enabled, now),
                () -> access.save(new RoleFeatureAccess(role, key, enabled, now)));
    }
}
