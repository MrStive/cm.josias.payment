package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.request.PaymentRequestId;
import java.util.Objects;
import java.util.UUID;

public class GetPaymentRequestByIdUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentRequestRepository paymentRequestRepository;

  public GetPaymentRequestByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentRequestRepository paymentRequestRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.paymentRequestRepository =
        Objects.requireNonNull(paymentRequestRepository, "paymentRequestRepository");
  }

  public PaymentRequestView execute(UUID requestId) {
    Objects.requireNonNull(requestId, "requestId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    return PaymentRequestMapping.toView(
        paymentRequestRepository.loadForApplication(PaymentRequestId.of(requestId), applicationId));
  }
}
