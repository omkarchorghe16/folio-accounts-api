package com.foliopro.accounts.account;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything saved about an account except the password. Money is stated in the currency of the account's country.
 *
 * @param age worked out from the date of birth when the response is made
 */
public record AccountResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        LocalDate dateOfBirth,
        int age,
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
        Instant createdAt) {

    public record Named(Long id, String name) {
    }

    public record FocusIndustry(Long industryId, String industryName, String sectorName) {
    }
}
