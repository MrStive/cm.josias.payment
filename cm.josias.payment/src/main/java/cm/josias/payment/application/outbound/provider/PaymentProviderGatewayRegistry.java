package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.provider.ProviderCode;

public interface PaymentProviderGatewayRegistry {

  PaymentProviderGateway resolve(ProviderCode code);

  boolean isRegistered(ProviderCode code);

  boolean isOperational(ProviderCode code);
}
