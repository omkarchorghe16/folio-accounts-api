package com.foliopro.accounts.account;

import com.foliopro.accounts.identity.Account;
import java.time.Instant;

/** An admin account as the admin list shows it: no password and no personal details beyond the name and email. */
public record AdminResponse(Long id, String username, String firstName, String lastName, String email, String status,
        Instant createdAt) {

    static AdminResponse from(Account account) {
        return new AdminResponse(account.getId(), account.getUsername(), account.getFirstName(), account.getLastName(),
                account.getEmail(), account.getStatus(), account.getCreatedAt());
    }
}
