package com.foliopro.accounts.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Sign in, renew a sign in, sign out, and the key that checks tokens")
public class AuthController {

    private final AuthService authService;
    private final TokenService tokenService;

    public AuthController(AuthService authService, TokenService tokenService) {
        this.authService = authService;
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with email and password",
            description = "401 for a wrong email or password (the answer never says which); 429 after too many "
                    + "wrong passwords, with Retry-After in seconds.")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/admin/login")
    @Operation(summary = "Sign in as the admin",
            description = "Development placeholder: the name and password come from configuration. The token has "
                    + "role ADMIN and no refresh token.")
    public TokenResponse loginAdmin(@Valid @RequestBody AdminLoginRequest request) {
        return authService.loginAdmin(request);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Swap a refresh token for a new access token and refresh token",
            description = "The old refresh token stops working. 401 when it is unknown, used, ended or expired.")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sign out", description = "Ends the sign in of the refresh token. Always 204.")
    public void logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request);
    }

    @GetMapping(value = "/jwks", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get the public key that checks access tokens",
            description = "A JWK Set (RS256). The other Folio services load it to check tokens.")
    public String getPublicKeys() {
        return tokenService.publicKeySet();
    }
}
