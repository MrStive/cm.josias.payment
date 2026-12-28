package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.views.AvailablePaymentMethodView;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Discovers payment methods currently available for client applications: only active providers in
 * the active environment with an operational connector (circuit not open) and provisioned secrets.
 */
public class ListAvailablePaymentMethodsUseCase {

  private final PaymentProviderRepository providerRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final ProviderSecretResolver secretResolver;
  private final SupportedCurrencies supportedCurrencies;
  private final ProviderEnvironment activeEnvironment;

  public ListAvailablePaymentMethodsUseCase(
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      ProviderSecretResolver secretResolver,
      SupportedCurrencies supportedCurrencies,
      ProviderEnvironment activeEnvironment) {
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.secretResolver = Objects.requireNonNull(secretResolver, "secretResolver");
    this.supportedCurrencies = Objects.requireNonNull(supportedCurrencies, "supportedCurrencies");
    this.activeEnvironment = Objects.requireNonNull(activeEnvironment, "activeEnvironment");
  }

  public List<AvailablePaymentMethodView> execute(@Nullable String rawCurrency) {
    CurrencyCode currency =
        rawCurrency == null || rawCurrency.isBlank()
            ? CurrencyCode.of("XAF")
            : CurrencyCode.of(rawCurrency);
    supportedCurrencies.requireSupported(currency);

    List<AvailablePaymentMethodView> result = new ArrayList<>();
    for (PaymentProvider provider : providerRepository.findActiveByEnvironment(activeEnvironment)) {
      if (!provider.getSupportedCurrencies().contains(currency)) {
        continue;
      }
      if (!gatewayRegistry.isOperational(provider.getCode())) {
        continue;
      }
      if (!secretResolver.hasRequiredSecrets(
          provider.getConfigurationReference(),
          provider.getEnvironment(),
          provider.getAuthMechanism())) {
        continue;
      }
      for (PaymentMethod method : provider.getSupportedMethods()) {
        result.add(
            new AvailablePaymentMethodView(
                method.name(),
                provider.getCode().value(),
                currency.value(),
                provider.isSupportsRefund(),
                provider.isSupportsStatusCheck(),
                provider.isSupportsSubaccountSplit(),
                provider.getMinAmount(),
                provider.getMaxAmount()));
      }
    }
    result.sort(
        Comparator.comparing(AvailablePaymentMethodView::paymentMethod)
            .thenComparing(AvailablePaymentMethodView::providerCode));
    return List.copyOf(result);
  }
}
