package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface ManualPaymentRepository {

  void insert(ManualPayment manualPayment);

  ManualPayment update(ManualPayment manualPayment);

  ManualPayment loadForApplication(ManualPaymentId id, ApplicationId applicationId);

  Optional<ManualPayment> findForApplication(ManualPaymentId id, ApplicationId applicationId);

  List<ManualPaymentView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable ManualPaymentStatus status,
      @Nullable PaymentMethod paymentMethod,
      @Nullable String externalReference,
      @Nullable String payerReference,
      PageSpec page);

  List<ManualPayment> findPotentialDuplicates(
      ApplicationId applicationId,
      PaymentMethod paymentMethod,
      Money amount,
      String payerReference,
      String externalReference);
}
