package com.foliopro.accounts.feature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foliopro.accounts.common.security.Role;
import com.foliopro.accounts.common.config.CacheConfig;
import io.micrometer.core.instrument.MeterRegistry;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;

@SpringBootTest
class FeatureCacheTest {

    @Autowired
    private FeatureService features;

    @Autowired
    private CacheManager caches;

    @Autowired
    private MeterRegistry meters;

    @BeforeEach
    void startEmpty() {
        caches.getCache(CacheConfig.FEATURES).clear();
    }

    private CacheStats stats() {
        return ((CaffeineCache) caches.getCache(CacheConfig.FEATURES)).getNativeCache().stats();
    }

    private boolean enabled(List<FeatureResponse> list, String key) {
        return list.stream().filter(feature -> feature.key().equals(key)).findFirst().orElseThrow().isEnabled();
    }

    @Test
    void theSecondReadOfARoleComesFromTheCacheAndEachRoleHasItsOwnEntry() {
        long hits = stats().hitCount();
        List<FeatureResponse> first = features.listFeatures(Role.USER);
        List<FeatureResponse> second = features.listFeatures(Role.USER);
        features.listFeatures(Role.ADMIN);

        assertSame(first, second);
        assertEquals(hits + 1, stats().hitCount());
    }

    @Test
    void savingASwitchDropsTheCachedAnswersSoTheNextReadSeesIt() {
        assertTrue(enabled(features.listFeatures(Role.USER), "crypto"));
        features.listFeatures(Role.ADMIN);
        try {
            features.setEnabled("crypto", Role.USER, false);

            assertFalse(enabled(features.listFeatures(Role.USER), "crypto"));
            // The other role was dropped too: its next read is a miss, not a stale hit.
            long misses = stats().missCount();
            features.listFeatures(Role.ADMIN);
            assertEquals(misses + 1, stats().missCount());
        } finally {
            features.setEnabled("crypto", Role.USER, true);
        }
        assertTrue(enabled(features.listFeatures(Role.USER), "crypto"));
    }

    @Test
    void hitsAndMissesAreReportedToMicrometerForTheDashboard() {
        features.listFeatures(Role.USER);
        features.listFeatures(Role.USER);

        double reported = meters.get("cache.gets").tag("cache", CacheConfig.FEATURES).tag("result", "hit")
                .functionCounter().count();
        assertEquals(stats().hitCount(), reported, 0.0);
        assertTrue(reported >= 1.0);
    }
}
