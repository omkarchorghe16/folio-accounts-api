package com.foliopro.accounts.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Asking for a new recovery code: the person proves it is them with the password. */
public record RecoveryCodeRequest(
        @NotBlank(message = "Password is required") @Size(max = 72, message = "At most 72 characters")
        String currentPassword) {
}
