package com.foliopro.accounts.admin;

import com.foliopro.accounts.common.security.Role;
import com.foliopro.accounts.feature.FeatureAccessResponse;
import com.foliopro.accounts.feature.FeatureBatchRequest;
import com.foliopro.accounts.feature.FeatureService;
import com.foliopro.accounts.feature.Market;
import com.foliopro.accounts.feature.FeatureUpdateRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/features")
@Tag(name = "Admin features", description = "Choose which pages of the web app each role may open. Needs an admin token.")
public class AdminFeatureController {

    private final FeatureService featureService;

    public AdminFeatureController(FeatureService featureService) {
        this.featureService = featureService;
    }

    @GetMapping
    @Operation(summary = "List every page with the access of each role")
    public List<FeatureAccessResponse> listAccess() {
        return featureService.listAccess();
    }

    @PutMapping
    @Operation(summary = "Change several page and market switches at once",
            description = "Used by the Admin page's Submit button. Each change names a page and a role and any of isEnabled, "
                    + "usEnabled and indiaEnabled; only the switches named are changed, every other switch keeps its value. "
                    + "All changes are saved together or none are: 404 for an unknown page; 400 for a role that does not exist, "
                    + "a change that names no switch, or a market the page does not have. Answers the whole matrix.")
    public List<FeatureAccessResponse> setAccessInBatch(@Valid @RequestBody FeatureBatchRequest request) {
        featureService.applyChanges(request.changes());
        return featureService.listAccess();
    }

    @PutMapping("/{key}/roles/{role}")
    @Operation(summary = "Let a role open a page, or not",
            description = "404 for an unknown page; 400 for a role other than ADMIN or USER. Applies to everyone of the role.")
    public List<FeatureAccessResponse> setAccess(@PathVariable String key, @PathVariable Role role,
                                                 @Valid @RequestBody FeatureUpdateRequest request) {
        featureService.setEnabled(key, role, request.isEnabled());
        return featureService.listAccess();
    }

    @PutMapping("/{key}/roles/{role}/markets/{market}")
    @Operation(summary = "Let a role use one market (US or INDIA) on a page, or not",
            description = "404 for an unknown page; 400 for a role or market that does not exist, and for a market the page "
                    + "does not have (for example India on the US Watchlist). Applies to everyone of the role.")
    public List<FeatureAccessResponse> setMarketAccess(@PathVariable String key, @PathVariable Role role,
                                                       @PathVariable Market market,
                                                       @Valid @RequestBody FeatureUpdateRequest request) {
        featureService.setMarketEnabled(key, role, market, request.isEnabled());
        return featureService.listAccess();
    }
}
