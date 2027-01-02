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
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Which pages of each app a role may open, kept in the database so a change reaches every user of the role. The web app has
 * switches per role; a phone app has page switches for users only, because an admin sees every page there. The links to other
 * websites have switches for both roles in every app.
 */
@Service
public class FeatureService {

    private final FeatureFlagRepository pages;
    private final RoleFeatureAccessRepository webAccess;
    private final MobileFeatureAccessRepository mobileAccess;

    public FeatureService(FeatureFlagRepository pages, RoleFeatureAccessRepository webAccess,
                          MobileFeatureAccessRepository mobileAccess) {
        this.pages = pages;
        this.webAccess = webAccess;
        this.mobileAccess = mobileAccess;
    }

    /**
     * The pages of an app as one role sees them. A page or market with no row is on. Every signed-in page load asks for
     * this and it changes only when an admin saves a switch, so the answer is cached per role and app (see CacheConfig).
     */
    @Cacheable(CacheConfig.FEATURES)
    @Transactional(readOnly = true)
    public List<FeatureResponse> listFeatures(Role role, Platform platform) {
        Map<String, PageSwitches> byKey = switchesOf(role, platform);
        return pages.findAllByOrderBySortOrderAsc().stream().map(page -> {
            PageSwitches row = byKey.get(page.getKey());
            return new FeatureResponse(page.getKey(), page.getLabel(), isOn(row, switches -> switches.isEnabledFor(role)),
                    !page.hasUs() || isOn(row, switches -> switches.isMarketEnabled(Market.US)),
                    !page.hasIndia() || isOn(row, switches -> switches.isMarketEnabled(Market.INDIA)),
                    marketsOf(page).map(Market::name).toList());
        }).toList();
    }

    /** Every page of an app with the access of every role, and for pages with markets the access to each market. */
    @Transactional(readOnly = true)
    public List<FeatureAccessResponse> listAccess(Platform platform) {
        Map<Role, Map<String, PageSwitches>> byRole = new EnumMap<>(Role.class);
        for (Role role : Role.values()) {
            byRole.put(role, switchesOf(role, platform));
        }
        return pages.findAllByOrderBySortOrderAsc().stream().map(page -> {
            Map<String, Map<String, Boolean>> perMarket = new LinkedHashMap<>();
            marketsOf(page).forEach(market -> perMarket.put(market.name(),
                    perRole(byRole, page, (role, switches) -> switches.isMarketEnabled(market))));
            return new FeatureAccessResponse(page.getKey(), page.getLabel(),
                    perRole(byRole, page, (role, switches) -> switches.isEnabledFor(role)), List.copyOf(perMarket.keySet()), perMarket);
        }).toList();
    }

    @CacheEvict(value = CacheConfig.FEATURES, allEntries = true)
    @Transactional
    public void setEnabled(String key, Role role, Platform platform, boolean enabled) {
        findPage(key);
        rowOf(key, role, platform).setEnabledFor(role, enabled, Instant.now());
    }

    /**
     * Lets a role use one market on a page, or not.
     *
     * @throws ResourceNotFoundException   for an unknown page
     * @throws InvalidRegistrationException when the page has no such market, or for a page and the admins of a phone app
     */
    @CacheEvict(value = CacheConfig.FEATURES, allEntries = true)
    @Transactional
    public void setMarketEnabled(String key, Role role, Platform platform, Market market, boolean enabled) {
        FeatureFlag page = findPage(key);
        if (marketsOf(page).noneMatch(market::equals)) {
            throw new InvalidRegistrationException(Map.of("market", page.getLabel() + " has no " + market.name() + " part"));
        }
        rowOf(key, role, platform).setMarketEnabled(market, enabled, Instant.now());
    }

    /**
     * Changes several switches of one app in one transaction: all of them or none. Only the switches named in a change are
     * touched, every other switch keeps its value. A later change to the same switch wins.
     *
     * @throws ResourceNotFoundException    for an unknown page
     * @throws InvalidRegistrationException for a change that names no switch, a market the page does not have, or the admins
     *                                      of a phone app
     */
    @CacheEvict(value = CacheConfig.FEATURES, allEntries = true)
    @Transactional
    public void applyChanges(Platform platform, List<FeatureBatchRequest.Change> changes) {
        for (FeatureBatchRequest.Change change : changes) {
            if (!change.changesSomething()) {
                throw new InvalidRegistrationException(Map.of("changes", "Name at least one switch for " + change.key()));
            }
            if (change.isEnabled() != null) {
                setEnabled(change.key(), change.role(), platform, change.isEnabled());
            }
            if (change.usEnabled() != null) {
                setMarketEnabled(change.key(), change.role(), platform, Market.US, change.usEnabled());
            }
            if (change.indiaEnabled() != null) {
                setMarketEnabled(change.key(), change.role(), platform, Market.INDIA, change.indiaEnabled());
            }
        }
    }

    private FeatureFlag findPage(String key) {
        return pages.findById(key).orElseThrow(() -> new ResourceNotFoundException("Unknown feature"));
    }

    /** The saved switches by key; only the website links for an admin in a phone app, where every page is on. */
    private Map<String, PageSwitches> switchesOf(Role role, Platform platform) {
        List<? extends PageSwitches> rows = platform == Platform.WEB
                ? webAccess.findByRole(role) : mobileAccess.findByPlatform(platform);
        boolean hasPages = role != Role.ADMIN || platform.hasAdminPageSwitches();
        return rows.stream().filter(row -> hasPages || FeatureFlag.isWebsiteLink(row.getKey())).collect(Collectors.toMap(PageSwitches::getKey, Function.identity()));
    }

    /** The row to change, added when there is none yet; Hibernate writes it at the end of the transaction. */
    private PageSwitches rowOf(String key, Role role, Platform platform) {
        if (platform == Platform.WEB) {
            return webAccess.findById(new RoleFeatureAccess.Key(role, key))
                    .orElseGet(() -> webAccess.save(new RoleFeatureAccess(role, key)));
        }
        if (role == Role.ADMIN && !FeatureFlag.isWebsiteLink(key)) {
            throw new InvalidRegistrationException(Map.of("role", "Admins see every page in the phone apps"));
        }
        return mobileAccess.findById(new MobileFeatureAccess.Key(platform, key))
                .orElseGet(() -> mobileAccess.save(new MobileFeatureAccess(platform, key)));
    }

    private static Map<String, Boolean> perRole(Map<Role, Map<String, PageSwitches>> byRole, FeatureFlag page,
                                                BiPredicate<Role, PageSwitches> isSwitchOn) {
        Map<String, Boolean> access = new LinkedHashMap<>();
        byRole.forEach((role, byKey) -> access.put(role.name(), isOn(byKey.get(page.getKey()), switches -> isSwitchOn.test(role, switches))));
        return access;
    }

    private static boolean isOn(PageSwitches row, Predicate<PageSwitches> isSwitchOn) {
        return row == null || isSwitchOn.test(row);
    }

    private static Stream<Market> marketsOf(FeatureFlag page) {
        return Stream.of(Market.values()).filter(market -> market == Market.US ? page.hasUs() : page.hasIndia());
    }
}
