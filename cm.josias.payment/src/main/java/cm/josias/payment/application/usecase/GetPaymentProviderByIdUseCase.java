package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.provider.PaymentProviderId;
import java.util.Objects;
import java.util.UUID;

public class GetPaymentProviderByIdUseCase {

  private final PaymentProviderRepository providerRepository;

  public GetPaymentProviderByIdUseCase(PaymentProviderRepository providerRepository) {
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
  }

  public PaymentProviderView execute(UUID providerId) {
    Objects.requireNonNull(providerId, "providerId must not be null");
    return PaymentProviderMapping.toView(providerRepository.load(PaymentProviderId.of(providerId)));
  }
}
