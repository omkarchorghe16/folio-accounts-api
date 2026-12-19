package com.foliopro.accounts.auth;

/**
 * A sign in. Send the access token as "Authorization: Bearer ..." and keep the refresh token to get the next one.
 *
 * @param refreshToken keep it to renew the sign in; sending it to sign out ends the session
 * @param expiresInSeconds how long the access token works
 */
public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresInSeconds,
        Role role, Long accountId) {
}
