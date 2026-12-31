package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public class ListManualPaymentsUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;

  public ListManualPaymentsUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
  }

  public List<ManualPaymentView> execute(
      @Nullable String rawStatus,
      @Nullable String rawMethod,
      @Nullable String externalReference,
      @Nullable String payerReference,
      int page,
      int size) {
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    ManualPaymentStatus status = ManualPaymentMapping.parseOptionalStatus(rawStatus);
    PaymentMethod method = ManualPaymentMapping.parseOptionalMethod(rawMethod);
    String extFilter =
        externalReference == null || externalReference.isBlank() ? null : externalReference.trim();
    String payerFilter =
        payerReference == null || payerReference.isBlank() ? null : payerReference.trim();
    return manualPaymentRepository.findAllForApplication(
        applicationId, status, method, extFilter, payerFilter, PageSpec.of(page, size));
  }
}
