package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public class ListPaymentRequestsUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentRequestRepository paymentRequestRepository;

  public ListPaymentRequestsUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentRequestRepository paymentRequestRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.paymentRequestRepository =
        Objects.requireNonNull(paymentRequestRepository, "paymentRequestRepository");
  }

  public List<PaymentRequestView> execute(
      @Nullable String status,
      @Nullable String externalReference,
      @Nullable String payerReference,
      int page,
      int size) {
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentRequestStatus parsedStatus = PaymentRequestMapping.parseStatus(status);
    String normalizedExtRef =
        externalReference == null || externalReference.isBlank() ? null : externalReference;
    String normalizedPayerRef =
        payerReference == null || payerReference.isBlank() ? null : payerReference;
    return paymentRequestRepository.findAllForApplication(
        applicationId,
        parsedStatus,
        normalizedExtRef,
        normalizedPayerRef,
        new PageSpec(page, size));
  }
}
