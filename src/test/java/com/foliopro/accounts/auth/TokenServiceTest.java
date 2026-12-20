package com.foliopro.accounts.auth;

import com.foliopro.accounts.common.security.AuthProperties;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import com.foliopro.accounts.common.security.Role;
import com.foliopro.accounts.common.exception.InvalidTokenException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-18T10:00:00Z");

    private static AuthProperties properties(String privatePem, String publicPem) {
        return new AuthProperties("folio-accounts-api", 15, 30, 5, 15, "admin", "admin", privatePem, publicPem);
    }

    private static TokenService service(Instant at) {
        return new TokenService(properties("", ""), Clock.fixed(at, ZoneOffset.UTC));
    }

    @Test
    void aTokenCarriesTheAccountAndRoleAndExpires() {
        TokenService tokens = service(NOW);
        String token = tokens.createAccessToken(new AuthenticatedUser(42L, Role.USER, "session-1"));

        assertThat(tokens.readAccessToken(token)).isEqualTo(new AuthenticatedUser(42L, Role.USER, "session-1"));
        TokenService later = new TokenService(properties("", ""), Clock.fixed(NOW.plus(Duration.ofMinutes(16)),
                ZoneOffset.UTC));
        assertThatThrownBy(() -> later.readAccessToken(token)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void anAdminTokenHasTheAdminAccountAndTheSession() {
        TokenService tokens = service(NOW);

        AuthenticatedUser admin = tokens.readAccessToken(
                tokens.createAccessToken(new AuthenticatedUser(1L, Role.ADMIN, "session-9")));

        assertThat(admin.accountId()).isEqualTo(1L);
        assertThat(admin.role()).isEqualTo(Role.ADMIN);
        assertThat(admin.sessionId()).isEqualTo("session-9");
    }

    @Test
    void aTokenWithoutASessionIsRefused() {
        TokenService tokens = service(NOW);

        String token = tokens.createAccessToken(new AuthenticatedUser(5L, Role.USER, null));

        assertThatThrownBy(() -> tokens.readAccessToken(token)).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void aChangedTokenAndATokenFromAnotherKeyAreRefused() {
        TokenService tokens = service(NOW);
        TokenService other = service(NOW);
        String token = tokens.createAccessToken(new AuthenticatedUser(1L, Role.USER, "session-1"));
        String[] parts = token.split("\\.");
        String promoted = parts[0] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"1\",\"role\":\"ADMIN\",\"iss\":\"folio-accounts-api\",\"exp\":9999999999}".getBytes())
                + "." + parts[2];

        assertThatThrownBy(() -> tokens.readAccessToken(promoted)).isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> other.readAccessToken(token)).isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> tokens.readAccessToken("not a token")).isInstanceOf(InvalidTokenException.class);
        assertThatThrownBy(() -> tokens.readAccessToken("")).isInstanceOf(InvalidTokenException.class);
    }

    @Test
    void aConfiguredKeyPairSurvivesARestart() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        String privatePem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----";
        String publicPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----";
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        String token = new TokenService(properties(privatePem, publicPem), clock)
                .createAccessToken(new AuthenticatedUser(7L, Role.USER, "session-1"));

        assertThat(new TokenService(properties(privatePem.replace("\n", "\\n"), publicPem), clock)
                .readAccessToken(token).accountId()).isEqualTo(7L);
    }

    @Test
    void aSignedTokenMissingTheRoleTheSubjectOrTheSessionIsRefused() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        String privatePem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----";
        String publicPem = "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----";
        TokenService tokens = new TokenService(properties(privatePem, publicPem), Clock.fixed(NOW, ZoneOffset.UTC));
        Date expires = Date.from(NOW.plusSeconds(600));
        JWTClaimsSet complete = new JWTClaimsSet.Builder().issuer("folio-accounts-api").subject("5").claim("role", "USER")
                .claim("sid", "s").expirationTime(expires).build();

        // The same claims readAccessToken needs; only one is dropped each time.
        assertThat(tokens.readAccessToken(sign(pair, complete)).accountId()).isEqualTo(5L);
        for (String missing : new String[] {"role", "sub", "sid"}) {
            JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder(complete);
            builder.claim(missing, null);
            assertThatThrownBy(() -> tokens.readAccessToken(sign(pair, builder.build())))
                    .as("without " + missing).isInstanceOf(InvalidTokenException.class);
        }
    }

    private static String sign(KeyPair pair, JWTClaimsSet claims) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("accounts-1").build(), claims);
        jwt.sign(new RSASSASigner(pair.getPrivate()));
        return jwt.serialize();
    }

    @Test
    void anUnreadableKeyStopsTheService() {
        assertThatThrownBy(() -> new TokenService(properties("not a key", "not a key"), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }
}
