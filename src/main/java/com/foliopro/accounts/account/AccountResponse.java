package com.foliopro.accounts.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything saved about an account except the password. Money is stated in the currency of the account's country.
 *
 * @param age worked out from the date of birth when the response is made; null when no date of birth is saved
 * @param hasRecoveryCode false for an account made before recovery codes: the person should make one
 * @param mustChangePassword true after an admin gave a temporary password: the person must choose their own
 */
public record AccountResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        LocalDate dateOfBirth,
        Integer age,
        String countryCode,
        String countryName,
        String currencyCode,
        String stateCode,
        String stateName,
        String city,
        String address,
        Named profession,
        BigDecimal annualIncome,
        Integer riskTolerance,
        Integer riskCapacity,
        BigDecimal retirementTargetAmount,
        Integer retirementTargetYear,
        BigDecimal currentYearTarget,
        List<FocusIndustry> investmentFocus,
        Instant createdAt,
        boolean hasRecoveryCode,
        boolean mustChangePassword) {

    public record Named(Long id, String name) {
    }

    public record FocusIndustry(Long industryId, String industryName, String sectorName) {
    }
}
