package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import java.util.Objects;
import java.util.UUID;

public class GetPaymentRequestByIdUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentRequestRepository paymentRequestRepository;
  private final PaymentTransactionRepository paymentTransactionRepository;

  public GetPaymentRequestByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentRequestRepository paymentRequestRepository,
      PaymentTransactionRepository paymentTransactionRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.paymentRequestRepository =
        Objects.requireNonNull(paymentRequestRepository, "paymentRequestRepository");
    this.paymentTransactionRepository =
        Objects.requireNonNull(paymentTransactionRepository, "paymentTransactionRepository");
  }

  public PaymentRequestView execute(UUID requestId) {
    Objects.requireNonNull(requestId, "requestId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentRequestId id = PaymentRequestId.of(requestId);
    PaymentRequest request = paymentRequestRepository.loadForApplication(id, applicationId);
    var attempts = paymentTransactionRepository.findSummariesByPaymentRequestId(applicationId, id);
    return PaymentRequestMapping.toView(request, attempts);
  }
}
