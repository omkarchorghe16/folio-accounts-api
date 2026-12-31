package com.foliopro.accounts.common.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.time.Duration;

/**
 * In-memory caches (Caffeine), one per kind of read that is asked for often and changes rarely. Each entry also expires
 * after {@link #FEATURES_TTL}, so a change made by another instance, or straight in the database, shows up within that
 * time even when no eviction reached this instance. Hit and miss counts are reported as {@code cache.gets} (Prometheus
 * {@code cache_gets_total}, tag {@code cache}) because statistics are recorded.
 */
@Configuration
// Outside the transaction proxy (the default order is the same as the transaction advice's, which is a tie): a
// @CacheEvict then runs after the commit, so no request can load the old rows between the eviction and the commit.
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1)
public class CacheConfig {
    /** Page switches per role and app, {@code FeatureService.listFeatures}. */
    public static final String FEATURES = "features";
    static final Duration FEATURES_TTL = Duration.ofMinutes(5);

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager();
        manager.registerCustomCache(FEATURES, Caffeine.newBuilder()
                .expireAfterWrite(FEATURES_TTL)
                .maximumSize(100)
                .recordStats()
                .build());
        manager.setAllowNullValues(false);
        return manager;
    }
}
