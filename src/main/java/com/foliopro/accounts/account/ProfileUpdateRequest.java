package com.foliopro.accounts.account;

import com.foliopro.accounts.registration.RegistrationRequest;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A person's changes to their own profile. It replaces every detail (send the whole form), so an optional value left
 * out is cleared. The email and password are not here: the email cannot be changed yet, and the password has its own call.
 */
public record ProfileUpdateRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 60, message = "At most 60 characters")
        @Pattern(regexp = RegistrationRequest.NAME_PATTERN, message = "Use letters, spaces, apostrophes and hyphens")
        String firstName,
        @NotBlank(message = "Last name is required")
        @Size(max = 60, message = "At most 60 characters")
        @Pattern(regexp = RegistrationRequest.NAME_PATTERN, message = "Use letters, spaces, apostrophes and hyphens")
        String lastName,
        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,
        @NotBlank(message = "Country is required")
        @Size(max = 5, message = "Not a known country")
        String countryCode,
        @Size(max = 10, message = "Not a known state")
        String stateCode,
        @Size(max = 80, message = "At most 80 characters")
        String city,
        @Size(max = 200, message = "At most 200 characters")
        String address,
        Long professionId,
        @DecimalMin(value = "0", message = "Cannot be negative")
        @DecimalMax(value = "1000000000000", message = "Too large")
        @Digits(integer = 13, fraction = 2, message = "At most 2 decimals")
        BigDecimal annualIncome,
        @Min(value = 0, message = "Use 0 to 100") @Max(value = 100, message = "Use 0 to 100")
        Integer riskTolerance,
        @Min(value = 0, message = "Use 0 to 100") @Max(value = 100, message = "Use 0 to 100")
        Integer riskCapacity,
        @DecimalMin(value = "0", message = "Cannot be negative")
        @DecimalMax(value = "1000000000000", message = "Too large")
        @Digits(integer = 13, fraction = 2, message = "At most 2 decimals")
        BigDecimal retirementTargetAmount,
        @Min(value = 1900, message = "Not a valid year") @Max(value = 2300, message = "Not a valid year")
        Integer retirementTargetYear,
        @DecimalMin(value = "0", message = "Cannot be negative")
        @DecimalMax(value = "1000000000000", message = "Too large")
        @Digits(integer = 13, fraction = 2, message = "At most 2 decimals")
        BigDecimal currentYearTarget,
        @NotEmpty(message = "Pick at least one industry")
        @Size(max = 30, message = "Pick at most 30 industries")
        List<@NotNull(message = "Not a known industry") Long> industryIds) implements AccountDetails {
}
