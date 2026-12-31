package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PaymentEvidenceView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.manual.PaymentEvidence;
import java.util.List;

/** Append-only port storing references to external payment evidence files (P05). */
public interface PaymentEvidenceRepository {

  void append(PaymentEvidence evidence);

  List<PaymentEvidenceView> findByEntity(
      ApplicationId applicationId, PaymentEntityType entityType, String entityId);
}
