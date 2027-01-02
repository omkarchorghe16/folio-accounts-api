package com.foliopro.accounts.feature;

import com.foliopro.accounts.auth.AuthInterceptor;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounts/features")
@Tag(name = "Features", description = "Which pages of the web app, or of a phone app, the caller's role may open. Needs a token.")
public class FeatureController {

    private final FeatureService featureService;

    public FeatureController(FeatureService featureService) {
        this.featureService = featureService;
    }

    @GetMapping
    @Operation(summary = "List the pages and whether the caller's role may open them",
            description = "Each app hides the pages that are off for the role of the signed-in person. platform is WEB (also when left "
                    + "out), IOS or ANDROID; in a phone app every page is on for an admin. The keys that start with link- are links to other websites.")
    public List<FeatureResponse> listFeatures(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @Parameter(description = "The app that asks") @RequestParam(defaultValue = "WEB") Platform platform) {
        return featureService.listFeatures(user.role(), platform);
    }
}
