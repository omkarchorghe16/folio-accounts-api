package com.foliopro.accounts.feature;

import com.foliopro.accounts.common.security.Role;
import com.foliopro.accounts.common.config.CacheConfig;
import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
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

    /**
     * The pages as one role sees them. A page or market with no row for the role is on. Every signed-in page load asks
     * for this and it changes only when an admin saves a switch, so the answer is cached per role (see CacheConfig).
     */
    @Cacheable(CacheConfig.FEATURES)
    @Transactional(readOnly = true)
    public List<FeatureResponse> listFeatures(Role role) {
        Map<String, RoleFeatureAccess> byKey = access.findByRole(role).stream()
                .collect(Collectors.toMap(RoleFeatureAccess::getKey, row -> row));
        return pages.findAllByOrderBySortOrderAsc().stream().map(page -> {
            RoleFeatureAccess row = byKey.get(page.getKey());
            return new FeatureResponse(page.getKey(), page.getLabel(), row == null || row.isEnabled(),
                    !page.hasUs() || row == null || row.isUsEnabled(),
                    !page.hasIndia() || row == null || row.isIndiaEnabled(), marketsOf(page));
        }).toList();
    }

    private static List<String> marketsOf(FeatureFlag page) {
        List<String> markets = new ArrayList<>();
        if (page.hasUs()) {
            markets.add(Market.US.name());
        }
        if (page.hasIndia()) {
            markets.add(Market.INDIA.name());
        }
        return markets;
    }

    /** Every page with the access of every role, and for pages with markets the access of every role to each market. */
    @Transactional(readOnly = true)
    public List<FeatureAccessResponse> listAccess() {
        Map<Role, Map<String, RoleFeatureAccess>> byRole = new EnumMap<>(Role.class);
        for (Role role : Role.values()) {
            byRole.put(role, access.findByRole(role).stream()
                    .collect(Collectors.toMap(RoleFeatureAccess::getKey, row -> row)));
        }
        return pages.findAllByOrderBySortOrderAsc().stream().map(page -> {
            Map<String, Boolean> perRole = new LinkedHashMap<>();
            Map<String, Map<String, Boolean>> perMarket = new LinkedHashMap<>();
            List<String> markets = new ArrayList<>();
            if (page.hasUs()) {
                markets.add(Market.US.name());
                perMarket.put(Market.US.name(), new LinkedHashMap<>());
            }
            if (page.hasIndia()) {
                markets.add(Market.INDIA.name());
                perMarket.put(Market.INDIA.name(), new LinkedHashMap<>());
            }
            for (Role role : Role.values()) {
                RoleFeatureAccess row = byRole.get(role).get(page.getKey());
                perRole.put(role.name(), row == null || row.isEnabled());
                if (page.hasUs()) {
                    perMarket.get(Market.US.name()).put(role.name(), row == null || row.isUsEnabled());
                }
                if (page.hasIndia()) {
                    perMarket.get(Market.INDIA.name()).put(role.name(), row == null || row.isIndiaEnabled());
                }
            }
            return new FeatureAccessResponse(page.getKey(), page.getLabel(), perRole, markets, perMarket);
        }).toList();
    }

    @CacheEvict(value = CacheConfig.FEATURES, allEntries = true)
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

    /**
     * Lets a role use one market on a page, or not.
     *
     * @throws ResourceNotFoundException   for an unknown page
     * @throws InvalidRegistrationException when the page has no such market
     */
    @CacheEvict(value = CacheConfig.FEATURES, allEntries = true)
    @Transactional
    public void setMarketEnabled(String key, Role role, Market market, boolean enabled) {
        FeatureFlag page = pages.findById(key).orElseThrow(() -> new ResourceNotFoundException("Unknown feature"));
        boolean has = market == Market.US ? page.hasUs() : page.hasIndia();
        if (!has) {
            throw new InvalidRegistrationException(Map.of("market", page.getLabel() + " has no " + market.name() + " part"));
        }
        Instant now = Instant.now();
        RoleFeatureAccess row = access.findById(new RoleFeatureAccess.Key(role, key))
                .orElseGet(() -> new RoleFeatureAccess(role, key, true, now));
        row.setMarketEnabled(market, enabled, now);
        access.save(row);
    }

    /**
     * Changes several switches in one transaction: all of them or none. Only the switches named in a change are touched,
     * every other switch keeps its value. A later change to the same switch wins.
     *
     * @throws ResourceNotFoundException    for an unknown page
     * @throws InvalidRegistrationException for a change that names no switch, or a market the page does not have
     */
    @CacheEvict(value = CacheConfig.FEATURES, allEntries = true)
    @Transactional
    public void applyChanges(List<FeatureBatchRequest.Change> changes) {
        for (FeatureBatchRequest.Change change : changes) {
            if (!change.changesSomething()) {
                throw new InvalidRegistrationException(Map.of("changes", "Name at least one switch for " + change.key()));
            }
            if (change.isEnabled() != null) {
                setEnabled(change.key(), change.role(), change.isEnabled());
            }
            if (change.usEnabled() != null) {
                setMarketEnabled(change.key(), change.role(), Market.US, change.usEnabled());
            }
            if (change.indiaEnabled() != null) {
                setMarketEnabled(change.key(), change.role(), Market.INDIA, change.indiaEnabled());
            }
        }
    }
}
