package com.foliopro.accounts.account;

import com.foliopro.accounts.identity.Account;

import java.time.Instant;

/**
 * One line of the admin's account list: no income, address or other personal details. {@code locked} says that too many wrong
 * passwords or recovery codes lock the sign in right now, {@code hasRecoveryCode} that the person can reset the password
 * alone, and {@code mustChangePassword} that an admin's temporary password is still waiting to be replaced.
 */
public record AccountSummaryResponse(Long id, String firstName, String lastName, String email, String countryCode,
        String status, Instant createdAt, String role, boolean locked, boolean hasRecoveryCode,
        boolean mustChangePassword) {
    static AccountSummaryResponse from(Account account, boolean locked) {
        return new AccountSummaryResponse(account.getId(), account.getFirstName(), account.getLastName(),
                account.getContactEmail(), account.getCountryCode(), account.getStatus(), account.getCreatedAt(), account.getRole(),
                locked, account.hasRecoveryCode(), account.isMustChangePassword());
    }
}
