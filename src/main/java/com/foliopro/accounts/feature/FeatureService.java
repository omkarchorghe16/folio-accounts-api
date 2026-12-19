package com.foliopro.accounts.feature;

import com.foliopro.accounts.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** The on/off switches for the web app's pages, kept in the database so a change reaches every user. */
@Service
public class FeatureService {

    private final FeatureFlagRepository repository;

    public FeatureService(FeatureFlagRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<FeatureResponse> listFeatures() {
        return repository.findAllByOrderBySortOrderAsc().stream().map(FeatureResponse::from).toList();
    }

    @Transactional
    public FeatureResponse setEnabled(String key, boolean enabled) {
        FeatureFlag flag = repository.findById(key).orElseThrow(() -> new ResourceNotFoundException("Unknown feature"));
        flag.setEnabled(enabled, Instant.now());
        return FeatureResponse.from(flag);
    }
}
