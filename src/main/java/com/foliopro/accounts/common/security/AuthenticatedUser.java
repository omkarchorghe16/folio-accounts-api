package com.foliopro.accounts.common.security;

/**
 * Who a valid access token belongs to.
 *
 * @param accountId the account (the admin is an account too)
 * @param sessionId the session the token was made for; ending the session ends the token's use
 */
public record AuthenticatedUser(Long accountId, Role role, String sessionId) {
}
