package com.foliopro.accounts.account;

import com.foliopro.accounts.registration.RegistrationRequest;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A new admin. Without a password the admin gets an email with a link to choose their own. The other details of the account (birth date, country) start as placeholders. */
public record AdminCreateRequest(
        @NotBlank(message = "Username is required")
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,40}$", message = "Use 3 to 40 letters, digits, dots, dashes or underscores")
        String username,
        @Size(min = 8, max = 72, message = "Use 8 to 72 characters")
        @Pattern(regexp = RegistrationRequest.PASSWORD_PATTERN, message = "Use at least one letter and one digit")
        String password,
        @NotBlank(message = "First name is required") @Size(max = 60, message = "At most 60 characters")
        String firstName,
        @NotBlank(message = "Last name is required") @Size(max = 60, message = "At most 60 characters")
        String lastName,
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address")
        @Size(max = 254, message = "At most 254 characters")
        String email) {
}
