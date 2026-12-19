package com.foliopro.accounts.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Confirms deleting one's own account with the account's password. */
public record AccountDeleteRequest(
        @NotBlank(message = "Password is required") @Size(max = 72, message = "At most 72 characters") String password) {
}
