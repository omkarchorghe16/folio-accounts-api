package com.foliopro.accounts.recovery;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailChangeRequest(
        @NotBlank(message = "New email is required") @Email(message = "Enter a valid email address")
        @Size(max = 254, message = "At most 254 characters") String newEmail,
        @NotBlank(message = "Password is required") @Size(max = 72, message = "At most 72 characters") String password) {
}
