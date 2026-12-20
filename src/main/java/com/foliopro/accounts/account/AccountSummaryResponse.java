package com.foliopro.accounts.account;

import com.foliopro.accounts.identity.Account;
import java.time.Instant;

/** One line of the admin's account list: no income, address or other personal details. */
public record AccountSummaryResponse(Long id, String firstName, String lastName, String email, String countryCode,
        String status, Instant createdAt) {

    static AccountSummaryResponse from(Account account) {
        return new AccountSummaryResponse(account.getId(), account.getFirstName(), account.getLastName(),
                account.getEmail(), account.getCountryCode(), account.getStatus(), account.getCreatedAt());
    }
}
