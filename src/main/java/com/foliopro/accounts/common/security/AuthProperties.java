package com.foliopro.accounts.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of sign in and tokens (app.auth in application.yml).
 *
 * @param privateKeyPem PKCS#8 PEM of the signing key; blank creates a key at every start
 * @param publicKeyPem  X.509 PEM of the matching public key; needed when privateKeyPem is set
 */
@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(String issuer, int accessTokenMinutes, int refreshTokenDays, int maxFailedAttempts,
        int lockMinutes, String adminUsername, String adminPassword, String privateKeyPem, String publicKeyPem) {
}
