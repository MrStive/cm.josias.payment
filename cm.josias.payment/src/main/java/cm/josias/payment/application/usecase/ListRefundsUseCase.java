package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.refund.RefundExecutionMode;
import cm.josias.payment.domain.refund.RefundStatus;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public class ListRefundsUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final RefundRepository refundRepository;

  public ListRefundsUseCase(
      ClientApplicationContext clientApplicationContext, RefundRepository refundRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.refundRepository = Objects.requireNonNull(refundRepository, "refundRepository");
  }

  public List<RefundView> execute(
      @Nullable UUID originalPaymentId,
      @Nullable String rawStatus,
      @Nullable String rawExecutionMode,
      int page,
      int size) {
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    RefundStatus status = RefundMapping.parseOptionalStatus(rawStatus);
    RefundExecutionMode mode = RefundMapping.parseOptionalMode(rawExecutionMode);
    return refundRepository.findAllForApplication(
        applicationId, originalPaymentId, status, mode, PageSpec.of(page, size));
  }
}
