package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;

/** Runtime connection snapshot passed to a provider connector (never holds raw secrets). */
public record ProviderConnectionConfig(
    ProviderCode providerCode,
    ProviderEnvironment environment,
    String baseUrl,
    String configurationReference,
    boolean supportsRefund,
    boolean supportsStatusCheck,
    boolean supportsSubaccountSplit) {

  public static ProviderConnectionConfig from(PaymentProvider provider) {
    return new ProviderConnectionConfig(
        provider.getCode(),
        provider.getEnvironment(),
        provider.getBaseUrl(),
        provider.getConfigurationReference(),
        provider.isSupportsRefund(),
        provider.isSupportsStatusCheck(),
        provider.isSupportsSubaccountSplit());
  }
}
