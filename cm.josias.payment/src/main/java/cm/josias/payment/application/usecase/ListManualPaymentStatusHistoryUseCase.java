package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class ListManualPaymentStatusHistoryUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;

  public ListManualPaymentStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
  }

  public List<StatusHistoryView> execute(UUID manualPaymentId, int page, int size) {
    Objects.requireNonNull(manualPaymentId, "manualPaymentId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    manualPaymentRepository.loadForApplication(ManualPaymentId.of(manualPaymentId), applicationId);
    return statusHistoryRepository.findByEntity(
        applicationId,
        PaymentEntityType.MANUAL_PAYMENT,
        manualPaymentId.toString(),
        PageSpec.of(page, size));
  }
}
