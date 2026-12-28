package cm.josias.payment.application.outbound;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.MissingApplicationContextException;
import java.util.Optional;

/**
 * Resolves the authenticated client application identity strictly from the verified security
 * context (never from a request body field).
 */
public interface ClientApplicationContext {

  Optional<ApplicationId> currentApplicationId();

  default ApplicationId requireCurrentApplicationId() {
    return currentApplicationId().orElseThrow(MissingApplicationContextException::new);
  }

  Optional<String> currentAuthenticatedSubject();
}
