package cm.josias.payment.adapter.security;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.domain.common.ApplicationId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Extracts the authenticated client application identifier strictly from verified JWT claims
 * configured in {@code payment.security.application-id-claims} (default: {@code application_id},
 * {@code azp}, {@code client_id}).
 */
public class JwtClientApplicationContext implements ClientApplicationContext {

  private final List<String> applicationIdClaims;

  public JwtClientApplicationContext(List<String> applicationIdClaims) {
    this.applicationIdClaims = List.copyOf(applicationIdClaims);
  }

  @Override
  public Optional<ApplicationId> currentApplicationId() {
    return currentJwtAttributes()
        .flatMap(
            attributes -> {
              for (String claimName : applicationIdClaims) {
                Object value = attributes.get(claimName);
                if (value instanceof String raw && !raw.isBlank()) {
                  return Optional.of(ApplicationId.of(raw));
                }
              }
              return Optional.empty();
            });
  }

  @Override
  public Optional<String> currentAuthenticatedSubject() {
    return currentJwtAttributes()
        .map(attributes -> attributes.get(JwtClaimNames.SUB))
        .filter(String.class::isInstance)
        .map(String.class::cast)
        .filter(subject -> !subject.isBlank());
  }

  private static Optional<Map<String, Object>> currentJwtAttributes() {
    SecurityContext context = SecurityContextHolder.getContext();
    if (context == null) {
      return Optional.empty();
    }
    Authentication authentication = context.getAuthentication();
    if (authentication instanceof JwtAuthenticationToken jwtAuth) {
      return Optional.ofNullable(jwtAuth.getTokenAttributes());
    }
    return Optional.empty();
  }
}
