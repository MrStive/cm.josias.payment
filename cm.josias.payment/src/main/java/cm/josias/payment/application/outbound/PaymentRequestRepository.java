package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface PaymentRequestRepository {

  void insert(PaymentRequest request);

  PaymentRequest update(PaymentRequest request);

  PaymentRequest loadForApplication(PaymentRequestId id, ApplicationId applicationId);

  Optional<PaymentRequest> findForApplication(PaymentRequestId id, ApplicationId applicationId);

  List<PaymentRequest> findActiveByApplicationAndExternalReference(
      ApplicationId applicationId, String externalReference);

  List<PaymentRequestView> findAllForApplication(
      ApplicationId applicationId,
      @Nullable PaymentRequestStatus status,
      @Nullable String externalReference,
      @Nullable String payerReference,
      PageSpec page);

  List<PaymentRequest> findOverdueOpenRequests(Instant now, int limit);
}
