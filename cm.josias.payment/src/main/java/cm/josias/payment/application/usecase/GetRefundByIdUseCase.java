package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.refund.RefundId;
import java.util.Objects;
import java.util.UUID;

public class GetRefundByIdUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final RefundRepository refundRepository;

  public GetRefundByIdUseCase(
      ClientApplicationContext clientApplicationContext, RefundRepository refundRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.refundRepository = Objects.requireNonNull(refundRepository, "refundRepository");
  }

  public RefundView execute(UUID refundId) {
    Objects.requireNonNull(refundId, "refundId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    return RefundMapping.toView(
        refundRepository.loadForApplication(RefundId.of(refundId), applicationId));
  }
}
