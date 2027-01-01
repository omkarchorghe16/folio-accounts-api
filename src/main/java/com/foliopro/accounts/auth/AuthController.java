package com.foliopro.accounts.auth;

import com.foliopro.accounts.session.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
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
@SecurityRequirements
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
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, ClientInfo.from(http));
    }

    @PostMapping("/admin/login")
    @Operation(summary = "Sign in as the admin",
            description = "The admin is an account with the role ADMIN, signed in by username. The token has role "
                    + "ADMIN; like any sign in it is a session with a refresh token.")
    public TokenResponse loginAdmin(@Valid @RequestBody AdminLoginRequest request, HttpServletRequest http) {
        return authService.loginAdmin(request, ClientInfo.from(http));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Swap a refresh token for a new access token and refresh token",
            description = "The old refresh token stops working. 401 when it is unknown, used, ended or expired.")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request, HttpServletRequest http) {
        return authService.refresh(request, ClientInfo.from(http));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Sign out", description = "Ends the session of the refresh token and records it. Always 204.")
    public void logout(@Valid @RequestBody RefreshRequest request, HttpServletRequest http) {
        authService.logout(request, ClientInfo.from(http));
    }

    @GetMapping(value = "/jwks", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Get the public key that checks access tokens",
            description = "A JWK Set (RS256). The other Folio services load it to check tokens.")
    public String getPublicKeys() {
        return tokenService.publicKeySet();
    }
}
