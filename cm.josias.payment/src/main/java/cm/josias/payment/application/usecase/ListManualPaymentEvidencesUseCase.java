package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.views.PaymentEvidenceView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class ListManualPaymentEvidencesUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final PaymentEvidenceRepository evidenceRepository;

  public ListManualPaymentEvidencesUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentEvidenceRepository evidenceRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
    this.evidenceRepository = Objects.requireNonNull(evidenceRepository, "evidenceRepository");
  }

  public List<PaymentEvidenceView> execute(UUID manualPaymentId) {
    Objects.requireNonNull(manualPaymentId, "manualPaymentId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    manualPaymentRepository.loadForApplication(ManualPaymentId.of(manualPaymentId), applicationId);
    return evidenceRepository.findByEntity(
        applicationId, PaymentEntityType.MANUAL_PAYMENT, manualPaymentId.toString());
  }
}
