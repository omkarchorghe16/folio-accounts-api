package com.foliopro.accounts.site;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
public class SiteService {

    private static final String REGISTRATION_OPEN = "registrationOpen";

    private final SiteSettingRepository repository;

    public SiteService(SiteSettingRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public SiteSettings get() {
        Map<String, String> values = new HashMap<>();
        repository.findAll().forEach(setting -> values.put(setting.getKey(), setting.getValue()));
        return new SiteSettings(values.getOrDefault("legalName", ""), values.getOrDefault("registration", ""),
                values.getOrDefault("phone", ""), values.getOrDefault("email", ""), values.getOrDefault("address", ""),
                values.getOrDefault("website", ""), values.getOrDefault("androidUrl", ""),
                values.getOrDefault("iosUrl", ""), isOpen(values.get(REGISTRATION_OPEN)));
    }

    /** True unless the admin closed registration. */
    @Transactional(readOnly = true)
    public boolean isRegistrationOpen() {
        return repository.findById(REGISTRATION_OPEN).map(setting -> isOpen(setting.getValue())).orElse(true);
    }

    private static boolean isOpen(String value) {
        return !"false".equals(value);
    }

    /** Saves every detail (a missing one is saved empty) and answers what is now stored. */
    @Transactional
    public SiteSettings save(SiteSettings request) {
        Map<String, String> next = new HashMap<>();
        next.put("legalName", clean(request.legalName()));
        next.put("registration", clean(request.registration()));
        next.put("phone", clean(request.phone()));
        next.put("email", clean(request.email()));
        next.put("address", clean(request.address()));
        next.put("website", clean(request.website()));
        next.put("androidUrl", clean(request.androidUrl()));
        next.put("iosUrl", clean(request.iosUrl()));
        if (request.registrationOpen() != null) {
            next.put(REGISTRATION_OPEN, request.registrationOpen() ? "true" : "false");
        }
        for (SiteSetting setting : repository.findAll()) {
            if (next.containsKey(setting.getKey())) {
                setting.setValue(next.remove(setting.getKey()));
            }
        }
        return get();
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
