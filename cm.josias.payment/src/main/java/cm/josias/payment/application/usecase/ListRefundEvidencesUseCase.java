package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.views.PaymentEvidenceView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.refund.RefundId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class ListRefundEvidencesUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final RefundRepository refundRepository;
  private final PaymentEvidenceRepository evidenceRepository;

  public ListRefundEvidencesUseCase(
      ClientApplicationContext clientApplicationContext,
      RefundRepository refundRepository,
      PaymentEvidenceRepository evidenceRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.refundRepository = Objects.requireNonNull(refundRepository, "refundRepository");
    this.evidenceRepository = Objects.requireNonNull(evidenceRepository, "evidenceRepository");
  }

  public List<PaymentEvidenceView> execute(UUID refundId) {
    Objects.requireNonNull(refundId, "refundId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    refundRepository.loadForApplication(RefundId.of(refundId), applicationId);
    return evidenceRepository.findByEntity(
        applicationId, PaymentEntityType.REFUND, refundId.toString());
  }
}
