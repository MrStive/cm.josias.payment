package com.domeni.kapita.security.jwt.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.io.InputStream;
import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;

class KapitaJwtSecurityAutoConfigurationJwtDecoderTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(KapitaJwtSecurityAutoConfiguration.class))
          .withPropertyValues(
              "kapita.security.jwt.issuer=http://issuer.local",
              "kapita.security.jwt.audience=kapita-api",
              "kapita.security.jwt.public-key-location=classpath:security/test-jwt-public.pem");

  @Test
  void jwtDecoderAcceptsValidToken() {
    contextRunner.run(
        context -> {
          JwtDecoder decoder = context.getBean(JwtDecoder.class);

          var jwt = decoder.decode(token("http://issuer.local", "kapita-api"));

          assertThat(jwt.getSubject()).isEqualTo("user-1");
        });
  }

  @Test
  void jwtDecoderRejectsInvalidIssuer() {
    contextRunner.run(
        context -> {
          JwtDecoder decoder = context.getBean(JwtDecoder.class);

          assertThatThrownBy(() -> decoder.decode(token("http://evil.local", "kapita-api")))
              .isInstanceOf(JwtValidationException.class);
        });
  }

  @Test
  void jwtDecoderRejectsInvalidAudience() {
    contextRunner.run(
        context -> {
          JwtDecoder decoder = context.getBean(JwtDecoder.class);

          assertThatThrownBy(() -> decoder.decode(token("http://issuer.local", "other-api")))
              .isInstanceOf(JwtValidationException.class);
        });
  }

  private static String token(String issuer, String audience) throws Exception {
    RSAPrivateKey privateKey;
    try (InputStream input =
        KapitaJwtSecurityAutoConfigurationJwtDecoderTest.class
            .getClassLoader()
            .getResourceAsStream("security/test-jwt-private.pem")) {
      privateKey = RsaKeyConverters.pkcs8().convert(input);
    }
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .issuer(issuer)
            .audience(List.of(audience))
            .subject("user-1")
            .issueTime(Date.from(Instant.now()))
            .expirationTime(Date.from(Instant.now().plusSeconds(300)))
            .build();
    SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
    jwt.sign(new RSASSASigner(privateKey));
    return jwt.serialize();
  }
}
