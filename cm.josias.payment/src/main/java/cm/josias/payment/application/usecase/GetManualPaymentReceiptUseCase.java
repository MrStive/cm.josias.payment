package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.views.ManualPaymentReceiptView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.util.Objects;
import java.util.UUID;

public class GetManualPaymentReceiptUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;

  public GetManualPaymentReceiptUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
  }

  public ManualPaymentReceiptView execute(UUID manualPaymentId) {
    Objects.requireNonNull(manualPaymentId, "manualPaymentId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    return ManualPaymentMapping.toReceiptView(
        manualPaymentRepository.loadForApplication(
            ManualPaymentId.of(manualPaymentId), applicationId));
  }
}
