package com.foliopro.accounts.account;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** The details of an account that a person gives at registration and can change later. */
public interface AccountDetails {

    LocalDate dateOfBirth();

    String countryCode();

    String stateCode();

    String city();

    String address();

    Long professionId();

    BigDecimal annualIncome();

    Integer riskTolerance();

    Integer riskCapacity();

    BigDecimal retirementTargetAmount();

    Integer retirementTargetYear();

    BigDecimal currentYearTarget();

    List<Long> industryIds();
}
