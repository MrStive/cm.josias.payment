package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.ManualPaymentCorrectionRepository;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.views.ManualPaymentCorrectionView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class ListManualPaymentCorrectionsUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final ManualPaymentCorrectionRepository correctionRepository;

  public ListManualPaymentCorrectionsUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      ManualPaymentCorrectionRepository correctionRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
    this.correctionRepository =
        Objects.requireNonNull(correctionRepository, "correctionRepository");
  }

  public List<ManualPaymentCorrectionView> execute(UUID manualPaymentId) {
    Objects.requireNonNull(manualPaymentId, "manualPaymentId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    ManualPaymentId id = ManualPaymentId.of(manualPaymentId);
    manualPaymentRepository.loadForApplication(id, applicationId);
    return correctionRepository.findByManualPayment(applicationId, id);
  }
}
