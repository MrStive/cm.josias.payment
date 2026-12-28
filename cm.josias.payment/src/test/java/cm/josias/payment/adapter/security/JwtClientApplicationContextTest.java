package cm.josias.payment.adapter.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.MissingApplicationContextException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class JwtClientApplicationContextTest {

  private final JwtClientApplicationContext context =
      new JwtClientApplicationContext(List.of("application_id", "azp", "client_id"));

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void shouldPreferApplicationIdClaimOverFallbacks() {
    authenticate(
        Map.of(
            "sub", "user-42",
            "application_id", "APP-PRIMARY",
            "azp", "APP-AZP",
            "client_id", "APP-CLIENT"));

    assertThat(context.currentApplicationId()).contains(ApplicationId.of("APP-PRIMARY"));
    assertThat(context.requireCurrentApplicationId()).isEqualTo(ApplicationId.of("APP-PRIMARY"));
    assertThat(context.currentAuthenticatedSubject()).contains("user-42");
  }

  @Test
  void shouldFallbackToAzpThenClientId() {
    authenticate(Map.of("sub", "user-1", "azp", "APP-AZP"));
    assertThat(context.currentApplicationId()).contains(ApplicationId.of("APP-AZP"));

    authenticate(Map.of("sub", "user-1", "client_id", "APP-CLIENT"));
    assertThat(context.currentApplicationId()).contains(ApplicationId.of("APP-CLIENT"));
  }

  @Test
  void shouldThrowMissingApplicationContextWhenNoClaimPresent() {
    authenticate(Map.of("sub", "user-no-app"));

    assertThat(context.currentApplicationId()).isEmpty();
    assertThatThrownBy(context::requireCurrentApplicationId)
        .isInstanceOf(MissingApplicationContextException.class)
        .extracting(e -> ((MissingApplicationContextException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-403-001");
  }

  @Test
  void shouldRejectInvalidCharactersInApplicationIdClaim() {
    authenticate(Map.of("sub", "user-1", "application_id", "invalid app id!"));

    assertThatThrownBy(context::currentApplicationId)
        .isInstanceOf(InvalidDomainValueException.class)
        .extracting(e -> ((InvalidDomainValueException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-400-002");
  }

  private static void authenticate(Map<String, Object> claims) {
    Instant now = Instant.now();
    Jwt jwt = new Jwt("token", now, now.plusSeconds(3600), Map.of("alg", "RS256"), claims);
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
  }
}
