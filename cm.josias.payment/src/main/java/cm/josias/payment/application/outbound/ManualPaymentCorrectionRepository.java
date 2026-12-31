package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.ManualPaymentCorrectionView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.manual.ManualPaymentCorrection;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.util.List;

/** Append-only port storing traced manual payment corrections (P05). */
public interface ManualPaymentCorrectionRepository {

  void append(ManualPaymentCorrection correction);

  List<ManualPaymentCorrectionView> findByManualPayment(
      ApplicationId applicationId, ManualPaymentId manualPaymentId);
}
