package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import java.util.List;

/** Append-only port storing and querying lifecycle status transitions. */
public interface PaymentStatusHistoryRepository {

  void append(PaymentStatusChange change);

  List<StatusHistoryView> findByEntity(
      ApplicationId applicationId, PaymentEntityType entityType, String entityId, PageSpec page);
}
