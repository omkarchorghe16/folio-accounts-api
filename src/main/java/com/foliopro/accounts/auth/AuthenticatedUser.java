package com.foliopro.accounts.auth;

/**
 * Who a valid access token belongs to.
 *
 * @param accountId the account; null for the admin, who has no account
 */
public record AuthenticatedUser(Long accountId, Role role) {
}
