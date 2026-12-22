package com.foliopro.accounts.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The details of an admin that the admin list can change. All four are required. */
public record AdminUpdateRequest(
        @NotBlank(message = "Username is required")
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,40}$", message = "Use 3 to 40 letters, digits, dots, dashes or underscores")
        String username,
        @NotBlank(message = "First name is required") @Size(max = 60, message = "At most 60 characters")
        String firstName,
        @NotBlank(message = "Last name is required") @Size(max = 60, message = "At most 60 characters")
        String lastName,
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address")
        @Size(max = 254, message = "At most 254 characters")
        String email) {
}
