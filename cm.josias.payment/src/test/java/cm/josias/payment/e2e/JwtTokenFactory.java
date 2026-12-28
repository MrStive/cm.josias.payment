package cm.josias.payment.e2e;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import org.springframework.core.io.ClassPathResource;

/** Issues RS256 test JWTs signed with the test-only private key under src/test/resources. */
public final class JwtTokenFactory {

  private static final String DEFAULT_USER_ID = "e2e-test-user";
  private static final String ISSUER = "http://auth-service.local";
  private static final String AUDIENCE = "payment-api";
  private static final RSAPrivateKey PRIVATE_KEY = loadPrivateKey();
  private static final RSAPrivateKey FOREIGN_PRIVATE_KEY = generateForeignPrivateKey();

  private JwtTokenFactory() {}

  public static String tokenWithScopes(String... scopes) {
    return tokenWithScopes(DEFAULT_USER_ID, scopes);
  }

  public static String tokenWithScopes(String userId, String... scopes) {
    Instant now = Instant.now();
    return sign(
        PRIVATE_KEY, userId, ISSUER, AUDIENCE, now, now.plusSeconds(3600), null, null, scopes);
  }

  public static String tokenForApplication(String applicationId, String userId, String... scopes) {
    Instant now = Instant.now();
    return sign(
        PRIVATE_KEY,
        userId,
        ISSUER,
        AUDIENCE,
        now,
        now.plusSeconds(3600),
        applicationId,
        null,
        scopes);
  }

  public static String tokenWithAzpOnly(String azp, String userId, String... scopes) {
    Instant now = Instant.now();
    return sign(
        PRIVATE_KEY, userId, ISSUER, AUDIENCE, now, now.plusSeconds(3600), null, azp, scopes);
  }

  public static String expiredToken(String userId, String... scopes) {
    Instant now = Instant.now();
    return sign(
        PRIVATE_KEY,
        userId,
        ISSUER,
        AUDIENCE,
        now.minusSeconds(7200),
        now.minusSeconds(3600),
        null,
        null,
        scopes);
  }

  public static String tokenWithWrongIssuer(String userId, String... scopes) {
    Instant now = Instant.now();
    return sign(
        PRIVATE_KEY,
        userId,
        "http://untrusted-issuer.local",
        AUDIENCE,
        now,
        now.plusSeconds(3600),
        null,
        null,
        scopes);
  }

  public static String tokenWithWrongAudience(String userId, String... scopes) {
    Instant now = Instant.now();
    return sign(
        PRIVATE_KEY, userId, ISSUER, "other-api", now, now.plusSeconds(3600), null, null, scopes);
  }

  public static String invalidSignatureToken(String userId, String... scopes) {
    Instant now = Instant.now();
    return sign(
        FOREIGN_PRIVATE_KEY,
        userId,
        ISSUER,
        AUDIENCE,
        now,
        now.plusSeconds(3600),
        null,
        null,
        scopes);
  }

  private static String sign(
      RSAPrivateKey key,
      String userId,
      String issuer,
      String audience,
      Instant issuedAt,
      Instant expiresAt,
      String applicationId,
      String azp,
      String... scopes) {
    JWTClaimsSet.Builder builder =
        new JWTClaimsSet.Builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .subject(userId == null || userId.isBlank() ? DEFAULT_USER_ID : userId)
            .issueTime(Date.from(issuedAt))
            .expirationTime(Date.from(expiresAt))
            .claim("scope", String.join(" ", scopes));
    if (applicationId != null && !applicationId.isBlank()) {
      builder.claim("application_id", applicationId);
    }
    if (azp != null && !azp.isBlank()) {
      builder.claim("azp", azp);
    }
    JWTClaimsSet claims = builder.build();
    SignedJWT signedJwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).build(), claims);
    try {
      signedJwt.sign(new RSASSASigner(key));
      return signedJwt.serialize();
    } catch (JOSEException exception) {
      throw new IllegalStateException("Failed to sign test JWT", exception);
    }
  }

  private static RSAPrivateKey loadPrivateKey() {
    var resource = new ClassPathResource("security/jwt-private.pem");
    try (InputStream input = resource.getInputStream()) {
      String pem = new String(input.readAllBytes(), StandardCharsets.UTF_8);
      String normalized =
          pem.replace("-----BEGIN PRIVATE KEY-----", "")
              .replace("-----END PRIVATE KEY-----", "")
              .replaceAll("\\s+", "");
      byte[] der = Base64.getDecoder().decode(normalized);
      return (RSAPrivateKey)
          KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    } catch (IOException | NoSuchAlgorithmException | InvalidKeySpecException exception) {
      throw new IllegalStateException("Failed to load test RSA private key", exception);
    }
  }

  private static RSAPrivateKey generateForeignPrivateKey() {
    try {
      KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(2048);
      return (RSAPrivateKey) generator.generateKeyPair().getPrivate();
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("RSA algorithm unavailable", exception);
    }
  }
}
