package com.foliopro.accounts.feature;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounts/features")
@Tag(name = "Features", description = "Which pages of the web app are on. Needs a token.")
public class FeatureController {

    private final FeatureService featureService;

    public FeatureController(FeatureService featureService) {
        this.featureService = featureService;
    }

    @GetMapping
    @Operation(summary = "List the switches",
            description = "The web app hides the pages that are off, for every user. The same list for everyone.")
    public List<FeatureResponse> listFeatures() {
        return featureService.listFeatures();
    }
}
