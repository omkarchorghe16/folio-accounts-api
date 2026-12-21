package com.foliopro.accounts.auth;

import com.foliopro.accounts.common.security.Role;

/**
 * A sign in. Send the access token as "Authorization: Bearer ..." and keep the refresh token to get the next one.
 *
 * @param refreshToken keep it to renew the sign in; sending it to sign out ends the session
 * @param expiresInSeconds how long the access token works
 * @param mustChangePassword true after an admin gave a temporary password: send the person to choose their own
 */
public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresInSeconds,
        Role role, Long accountId, boolean mustChangePassword) {
}
