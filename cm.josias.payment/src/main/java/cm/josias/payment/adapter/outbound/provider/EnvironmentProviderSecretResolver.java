package cm.josias.payment.adapter.outbound.provider;

import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.config.PaymentProperties;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Resolves provider secrets from configured property bindings ({@code payment.providers.secrets.*})
 * or environment variables ({@code <KEY>_SECRET_KEY} / {@code <KEY>_WEBHOOK_SECRET_HASH}). Never
 * includes secret material in exception messages or logs.
 */
public class EnvironmentProviderSecretResolver implements ProviderSecretResolver {

  private final Map<String, PaymentProperties.SecretMaterial> configuredSecrets;
  private final Function<String, @Nullable String> envLookup;

  public EnvironmentProviderSecretResolver(
      Map<String, PaymentProperties.SecretMaterial> configuredSecrets) {
    this(configuredSecrets, System::getenv);
  }

  EnvironmentProviderSecretResolver(
      Map<String, PaymentProperties.SecretMaterial> configuredSecrets,
      Function<String, @Nullable String> envLookup) {
    this.configuredSecrets = configuredSecrets == null ? Map.of() : Map.copyOf(configuredSecrets);
    this.envLookup = envLookup;
  }

  @Override
  public String resolveApiSecretKey(
      String configurationReference, ProviderEnvironment environment) {
    return lookupApiSecretKey(configurationReference)
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "missing API secret key for reference " + configurationReference));
  }

  @Override
  public String resolveWebhookSecretHash(
      String configurationReference, ProviderEnvironment environment) {
    return lookupWebhookSecretHash(configurationReference)
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "missing webhook secret hash for reference " + configurationReference));
  }

  @Override
  public boolean hasRequiredSecrets(
      String configurationReference,
      ProviderEnvironment environment,
      ProviderAuthMechanism authMechanism) {
    return switch (authMechanism) {
      case NONE -> true;
      case BEARER_SECRET_KEY -> lookupApiSecretKey(configurationReference).isPresent();
      case HMAC_SIGNATURE -> lookupWebhookSecretHash(configurationReference).isPresent();
    };
  }

  private Optional<String> lookupApiSecretKey(String configurationReference) {
    String key = extractKey(configurationReference);
    PaymentProperties.SecretMaterial material = findMaterial(key);
    if (material != null
        && material.getApiSecretKey() != null
        && !material.getApiSecretKey().isBlank()) {
      return Optional.of(material.getApiSecretKey());
    }
    return lookupEnv(key + "_SECRET_KEY");
  }

  private Optional<String> lookupWebhookSecretHash(String configurationReference) {
    String key = extractKey(configurationReference);
    PaymentProperties.SecretMaterial material = findMaterial(key);
    if (material != null
        && material.getWebhookSecretHash() != null
        && !material.getWebhookSecretHash().isBlank()) {
      return Optional.of(material.getWebhookSecretHash());
    }
    return lookupEnv(key + "_WEBHOOK_SECRET_HASH");
  }

  private PaymentProperties.@Nullable SecretMaterial findMaterial(String key) {
    PaymentProperties.SecretMaterial direct = configuredSecrets.get(key);
    if (direct != null) {
      return direct;
    }
    PaymentProperties.SecretMaterial upper = configuredSecrets.get(key.toUpperCase(Locale.ROOT));
    if (upper != null) {
      return upper;
    }
    return configuredSecrets.get(key.toLowerCase(Locale.ROOT));
  }

  private Optional<String> lookupEnv(String envName) {
    String value = envLookup.apply(envName.toUpperCase(Locale.ROOT));
    if (value == null || value.isBlank()) {
      return Optional.empty();
    }
    return Optional.of(value);
  }

  private static String extractKey(String configurationReference) {
    int idx = configurationReference.indexOf(':');
    return idx >= 0 ? configurationReference.substring(idx + 1).trim() : configurationReference;
  }
}
