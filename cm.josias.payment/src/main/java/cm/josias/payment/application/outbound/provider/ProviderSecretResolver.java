package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderEnvironment;

/** Resolves externalized provider secret material without persisting or logging raw secrets. */
public interface ProviderSecretResolver {

  String resolveApiSecretKey(String configurationReference, ProviderEnvironment environment);

  String resolveWebhookSecretHash(String configurationReference, ProviderEnvironment environment);

  boolean hasRequiredSecrets(
      String configurationReference,
      ProviderEnvironment environment,
      ProviderAuthMechanism authMechanism);
}
