package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundExecutionMode;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public interface RefundRepository {

  void insert(Refund refund);

  Refund update(Refund refund);

  Refund loadForApplication(RefundId id, ApplicationId applicationId);

  Optional<Refund> findForApplication(RefundId id, ApplicationId applicationId);

  List<RefundView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable UUID originalPaymentId,
      @Nullable RefundStatus status,
      @Nullable RefundExecutionMode executionMode,
      PageSpec page);

  BigDecimal sumReservedOrConfirmedAmount(
      ApplicationId applicationId, PaymentEntityType originalPaymentType, UUID originalPaymentId);

  boolean existsConfirmedForOriginalPayment(
      ApplicationId applicationId, PaymentEntityType originalPaymentType, UUID originalPaymentId);
}
