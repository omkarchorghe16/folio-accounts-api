package com.foliopro.accounts.auth;

import com.foliopro.accounts.common.security.AuthProperties;
import com.foliopro.accounts.common.security.AuthenticatedUser;
import com.foliopro.accounts.common.security.Role;
import com.foliopro.accounts.common.exception.InvalidTokenException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

/**
 * Signs and checks access tokens (RS256 JWT). The other services check them with the public key from
 * {@code /api/v1/auth/jwks}, so only this service can make a token. A token holds the account id and the role, no
 * personal details.
 */
@Service
public class TokenService {
    private static final Logger log = LoggerFactory.getLogger(TokenService.class);
    private static final String ROLE_CLAIM = "role";
    private static final String SESSION_CLAIM = "sid";
    private static final String KEY_ID = "accounts-1";

    private final AuthProperties properties;
    private final Clock clock;
    private final RSAPrivateKey privateKey;
    private final RSAPublicKey publicKey;

    public TokenService(AuthProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
        KeyPair keyPair = loadOrCreateKeys(properties);
        this.privateKey = (RSAPrivateKey) keyPair.getPrivate();
        this.publicKey = (RSAPublicKey) keyPair.getPublic();
    }

    public String createAccessToken(AuthenticatedUser user) {
        Instant now = clock.instant();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(properties.issuer())
                .subject(user.accountId().toString())
                .claim(ROLE_CLAIM, user.role().name())
                .claim(SESSION_CLAIM, user.sessionId())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(accessTokenLifetime())))
                .jwtID(UUID.randomUUID().toString())
                .build();
        try {
            SignedJWT token = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY_ID).build(), claims);
            token.sign(new RSASSASigner(privateKey));
            return token.serialize();
        } catch (JOSEException exception) {
            throw new IllegalStateException("Cannot sign the access token", exception);
        }
    }

    /** @throws InvalidTokenException when the token is not ours, was changed, or has expired */
    public AuthenticatedUser readAccessToken(String token) {
        try {
            SignedJWT parsed = SignedJWT.parse(token);
            if (!JWSAlgorithm.RS256.equals(parsed.getHeader().getAlgorithm())
                    || !parsed.verify(new RSASSAVerifier(publicKey))) {
                throw new InvalidTokenException();
            }
            JWTClaimsSet claims = parsed.getJWTClaimsSet();
            Date expires = claims.getExpirationTime();
            if (!properties.issuer().equals(claims.getIssuer()) || expires == null
                    || !expires.toInstant().isAfter(clock.instant())) {
                throw new InvalidTokenException();
            }
            String roleName = claims.getStringClaim(ROLE_CLAIM);
            String sessionId = claims.getStringClaim(SESSION_CLAIM);
            String subject = claims.getSubject();
            if (roleName == null || subject == null || sessionId == null || sessionId.isBlank()) {
                throw new InvalidTokenException();
            }
            return new AuthenticatedUser(Long.valueOf(subject), Role.valueOf(roleName), sessionId);
        } catch (ParseException | JOSEException | IllegalArgumentException exception) {
            throw new InvalidTokenException();
        }
    }

    public Duration accessTokenLifetime() {
        return Duration.ofMinutes(properties.accessTokenMinutes());
    }

    /** The public key in the JWK Set format other services load to check tokens. */
    public String publicKeySet() {
        RSAKey key = new RSAKey.Builder(publicKey).keyID(KEY_ID).algorithm(JWSAlgorithm.RS256)
                .keyUse(com.nimbusds.jose.jwk.KeyUse.SIGNATURE).build();
        return new JWKSet(key).toString();
    }

    // ---- Keys ----

    private static KeyPair loadOrCreateKeys(AuthProperties properties) {
        try {
            if (properties.privateKeyPem() != null && !properties.privateKeyPem().isBlank()) {
                KeyFactory factory = KeyFactory.getInstance("RSA");
                RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(
                        new PKCS8EncodedKeySpec(decodePem(properties.privateKeyPem())));
                RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
                        new X509EncodedKeySpec(decodePem(properties.publicKeyPem())));
                return new KeyPair(publicKey, privateKey);
            }
            log.warn("No token signing key is configured: a key was created for this run, so tokens stop working "
                    + "when the service restarts. Set AUTH_PRIVATE_KEY_PEM and AUTH_PUBLIC_KEY_PEM.");
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | IllegalArgumentException exception) {
            throw new IllegalStateException("The token signing key is not valid", exception);
        }
    }

    private static byte[] decodePem(String pem) {
        String body = pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\\\n|\\s", "");
        return Base64.getDecoder().decode(body);
    }
}
