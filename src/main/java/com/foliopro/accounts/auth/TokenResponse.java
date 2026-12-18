package com.foliopro.accounts.auth;

/**
 * A sign in. Send the access token as "Authorization: Bearer ..." and keep the refresh token to get the next one.
 *
 * @param refreshToken null for the admin, who signs in again instead
 * @param expiresInSeconds how long the access token works
 */
public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresInSeconds,
        Role role, Long accountId) {
}
