package com.foliopro.accounts.recovery;

import com.foliopro.accounts.registration.RegistrationRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "The link is incomplete") @Size(max = 100, message = "The link is not valid") String token,
        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 72, message = "Use 8 to 72 characters")
        @Pattern(regexp = RegistrationRequest.PASSWORD_PATTERN, message = "Use at least one letter and one digit")
        String newPassword) {
}
