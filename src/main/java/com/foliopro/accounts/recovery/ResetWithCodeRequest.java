package com.foliopro.accounts.recovery;

import com.foliopro.accounts.registration.RegistrationRequest;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * "I forgot my password" without email: the account's email, the recovery code kept since registration, and the new password.
 *
 * @param recoveryCode the code as shown (hyphens, spaces and case do not matter)
 */
public record ResetWithCodeRequest(
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email address")
        @Size(max = 254, message = "At most 254 characters") String email,
        @NotBlank(message = "The recovery code is required") @Size(max = 40, message = "The recovery code is not valid")
        String recoveryCode,
        @NotBlank(message = "New password is required")
        @Size(min = 8, max = 72, message = "Use 8 to 72 characters")
        @Pattern(regexp = RegistrationRequest.PASSWORD_PATTERN, message = "Use at least one letter and one digit")
        String newPassword) {
}
