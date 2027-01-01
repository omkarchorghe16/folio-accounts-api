package com.foliopro.accounts.registration;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/registration")
@SecurityRequirements
@Tag(name = "Registration", description = "Creating a new account")
public class RegistrationController {

    private final RegistrationService registrationService;
    private final RegistrationOptionsService registrationOptionsService;

    public RegistrationController(RegistrationService registrationService,
            RegistrationOptionsService registrationOptionsService) {
        this.registrationService = registrationService;
        this.registrationOptionsService = registrationOptionsService;
    }

    @GetMapping("/options")
    @Operation(summary = "Get the lists of the registration form",
            description = "Professions, countries with their states, and investment sectors with their industries. "
                    + "Hidden entries are left out. No sign in needed.")
    public RegistrationOptionsResponse getOptions() {
        return registrationOptionsService.getOptions();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new account",
            description = "No sign in needed. 201 with the saved account (no password) and the recovery code, shown only "
                    + "now; 400 with the field messages in details; 403 when the admin closed registration; 409 when the "
                    + "email already has an account. Sign in afterwards.")
    public RegistrationResponse registerAccount(@Valid @RequestBody RegistrationRequest request) {
        return registrationService.registerAccount(request);
    }
}
