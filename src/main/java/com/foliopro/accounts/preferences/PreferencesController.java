package com.foliopro.accounts.preferences;

import com.foliopro.accounts.auth.AuthInterceptor;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts/me/preferences")
@Tag(name = "Preferences", description = "The signed-in person's Settings choices. Needs a token.")
public class PreferencesController {

    private final PreferencesService service;

    public PreferencesController(PreferencesService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "My Settings choices", description = "The defaults when nothing was saved yet.")
    public PreferencesResponse get(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user) {
        return service.get(user.accountId());
    }

    @PutMapping
    @Operation(summary = "Save my Settings choices",
            description = "Send all seven. 400 for a start page that is not a page key, or a value outside the allowed ones.")
    public PreferencesResponse save(
            @Parameter(hidden = true) @RequestAttribute(AuthInterceptor.USER_ATTRIBUTE) AuthenticatedUser user,
            @Valid @RequestBody PreferencesRequest request) {
        return service.save(user.accountId(), request);
    }
}
