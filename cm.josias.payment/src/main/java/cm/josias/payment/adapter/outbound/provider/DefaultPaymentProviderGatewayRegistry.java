package cm.josias.payment.adapter.outbound.provider;

import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.UnsupportedProviderConnectorException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public class DefaultPaymentProviderGatewayRegistry implements PaymentProviderGatewayRegistry {

  private final Map<String, PaymentProviderGateway> gatewaysByCode;
  private final CircuitBreakerRegistry circuitBreakerRegistry;

  public DefaultPaymentProviderGatewayRegistry(
      List<PaymentProviderGateway> gateways, CircuitBreakerRegistry circuitBreakerRegistry) {
    this.gatewaysByCode =
        gateways.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    g -> g.supportedProviderCode().toUpperCase(Locale.ROOT), Function.identity()));
    this.circuitBreakerRegistry = circuitBreakerRegistry;
  }

  @Override
  public PaymentProviderGateway resolve(ProviderCode code) {
    PaymentProviderGateway gateway = gatewaysByCode.get(code.value());
    if (gateway == null) {
      throw new UnsupportedProviderConnectorException(
          "no connector registered for provider code: " + code.value());
    }
    return gateway;
  }

  @Override
  public boolean isRegistered(ProviderCode code) {
    return gatewaysByCode.containsKey(code.value());
  }

  @Override
  public boolean isOperational(ProviderCode code) {
    if (!isRegistered(code)) {
      return false;
    }
    CircuitBreaker.State state = circuitBreakerRegistry.circuitBreaker(code.value()).getState();
    return state != CircuitBreaker.State.OPEN && state != CircuitBreaker.State.FORCED_OPEN;
  }
}
