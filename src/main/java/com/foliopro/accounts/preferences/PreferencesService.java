package com.foliopro.accounts.preferences;

import com.foliopro.accounts.common.exception.InvalidRegistrationException;
import com.foliopro.accounts.feature.FeatureFlagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class PreferencesService {
    private static final PreferencesResponse DEFAULTS = new PreferencesResponse(null, "US", false, "DMY", "AUTO", false, "GEMINI", "DARK");

    private final AccountPreferencesRepository repository;
    private final FeatureFlagRepository features;

    public PreferencesService(AccountPreferencesRepository repository, FeatureFlagRepository features) {
        this.repository = repository;
        this.features = features;
    }

    @Transactional(readOnly = true)
    public PreferencesResponse get(long accountId) {
        return repository.findById(accountId).map(PreferencesService::toResponse).orElse(DEFAULTS);
    }

    @Transactional
    public PreferencesResponse save(long accountId, PreferencesRequest request) {
        String startPage = request.startPage() == null || request.startPage().isBlank() ? null : request.startPage().trim();
        if (startPage != null && !features.existsById(startPage)) {
            throw new InvalidRegistrationException(Map.of("startPage", "is not a page of the app"));
        }
        AccountPreferences preferences = repository.findById(accountId).orElseGet(() -> new AccountPreferences(accountId));
        preferences.update(request, startPage);
        return toResponse(repository.save(preferences));
    }

    private static PreferencesResponse toResponse(AccountPreferences p) {
        return new PreferencesResponse(p.getStartPage(), p.getDefaultMarket(), p.isHideAmounts(), p.getDateFormat(),
                p.getNumberFormat(), p.isCompactTables(), p.getAiProvider(), p.getTheme());
    }
}
