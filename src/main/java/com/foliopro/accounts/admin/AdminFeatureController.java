package com.foliopro.accounts.admin;

import com.foliopro.accounts.feature.FeatureResponse;
import com.foliopro.accounts.feature.FeatureService;
import com.foliopro.accounts.feature.FeatureUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/features")
@Tag(name = "Admin features", description = "Turn pages of the web app on or off for every user. Needs an admin token.")
public class AdminFeatureController {

    private final FeatureService featureService;

    public AdminFeatureController(FeatureService featureService) {
        this.featureService = featureService;
    }

    @PutMapping("/{key}")
    @Operation(summary = "Turn a page on or off for every user", description = "404 for an unknown key.")
    public FeatureResponse setFeature(@PathVariable String key, @Valid @RequestBody FeatureUpdateRequest request) {
        return featureService.setEnabled(key, request.isEnabled());
    }
}
