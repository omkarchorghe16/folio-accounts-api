package com.foliopro.accounts.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminLoginRequest(
        @NotBlank(message = "Username is required") @Size(max = 80, message = "At most 80 characters")
        String username,
        @NotBlank(message = "Password is required") @Size(max = 72, message = "At most 72 characters")
        String password) {
}
