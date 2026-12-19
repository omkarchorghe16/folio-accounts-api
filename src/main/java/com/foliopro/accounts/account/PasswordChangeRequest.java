package com.foliopro.accounts.account;

import com.foliopro.accounts.registration.RegistrationRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(
        @NotBlank(message = "Current password is required") @Size(max = 72, message = "At most 72 characters")
        String currentPassword,
        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 72, message = "Use 8 to 72 characters")
        @Pattern(regexp = RegistrationRequest.PASSWORD_PATTERN, message = "Use at least one letter and one digit")
        String newPassword) {
}
