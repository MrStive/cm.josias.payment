package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.request.PaymentRequestId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class ListPaymentRequestStatusHistoryUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentRequestRepository paymentRequestRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;

  public ListPaymentRequestStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.paymentRequestRepository =
        Objects.requireNonNull(paymentRequestRepository, "paymentRequestRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
  }

  public List<StatusHistoryView> execute(UUID requestId, int page, int size) {
    Objects.requireNonNull(requestId, "requestId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentRequestId id = PaymentRequestId.of(requestId);
    paymentRequestRepository.loadForApplication(id, applicationId);
    return statusHistoryRepository.findByEntity(
        applicationId,
        PaymentEntityType.PAYMENT_REQUEST,
        id.value().toString(),
        new PageSpec(page, size));
  }
}
