package com.foliopro.accounts.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Email is required") @Size(max = 254, message = "At most 254 characters") String email,
        @NotBlank(message = "Password is required") @Size(max = 72, message = "At most 72 characters")
        String password) {
}
