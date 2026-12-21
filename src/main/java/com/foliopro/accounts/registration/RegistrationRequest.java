package com.foliopro.accounts.registration;

import com.foliopro.accounts.account.AccountDetails;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What a new person tells us. Required: names, email, password and country. Everything else (date of birth, profession,
 * income, targets, investment focus) is optional and can be added on the profile; a blank optional text is saved as nothing.
 *
 * @param stateCode       a state of the country when it has states (United States, India); otherwise leave blank
 * @param annualIncome    a year's income before tax, in the currency of the country
 * @param riskTolerance   0 (avoid all risk) to 100 (accept any risk): how much the person is willing to risk
 * @param riskCapacity    0 to 100: how much loss the person can afford
 * @param industryIds     the industries of the investment focus, from the registration options; may be empty
 * @param website         a hidden field that people never fill in: a form-filling robot does, and is refused
 */
public record RegistrationRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 60, message = "At most 60 characters")
        @Pattern(regexp = RegistrationRequest.NAME_PATTERN, message = "Use letters, spaces, apostrophes and hyphens")
        String firstName,
        @NotBlank(message = "Last name is required")
        @Size(max = 60, message = "At most 60 characters")
        @Pattern(regexp = RegistrationRequest.NAME_PATTERN, message = "Use letters, spaces, apostrophes and hyphens")
        String lastName,
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a valid email address")
        @Size(max = 254, message = "At most 254 characters")
        String email,
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Use 8 to 72 characters")
        @Pattern(regexp = RegistrationRequest.PASSWORD_PATTERN, message = "Use at least one letter and one digit")
        String password,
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
        @Size(max = 30, message = "Pick at most 30 industries")
        List<@NotNull(message = "Not a known industry") Long> industryIds,
        @Size(max = 0, message = "Leave this empty")
        String website) implements AccountDetails {

    public static final String NAME_PATTERN = "^\\p{L}[\\p{L} '.-]*$";
    public static final String PASSWORD_PATTERN = "^(?=.*\\p{L})(?=.*\\d).+$";
}
