package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.refund.RefundId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class ListRefundStatusHistoryUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final RefundRepository refundRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;

  public ListRefundStatusHistoryUseCase(
      ClientApplicationContext clientApplicationContext,
      RefundRepository refundRepository,
      PaymentStatusHistoryRepository statusHistoryRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.refundRepository = Objects.requireNonNull(refundRepository, "refundRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
  }

  public List<StatusHistoryView> execute(UUID refundId, int page, int size) {
    Objects.requireNonNull(refundId, "refundId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    refundRepository.loadForApplication(RefundId.of(refundId), applicationId);
    return statusHistoryRepository.findByEntity(
        applicationId, PaymentEntityType.REFUND, refundId.toString(), PageSpec.of(page, size));
  }
}
