package cm.josias.payment.domain.request;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PaymentCancelledEvent(
    PaymentRequestId paymentRequestId,
    @Nullable UUID transactionId,
    ApplicationId applicationId,
    @Nullable String sourceSystem,
    String externalReference,
    String payerReference,
    Money amount,
    @Nullable String reason,
    Instant cancelledAt) {

  public PaymentCancelledEvent {
    Objects.requireNonNull(paymentRequestId, "paymentRequestId must not be null");
    Objects.requireNonNull(applicationId, "applicationId must not be null");
    Objects.requireNonNull(externalReference, "externalReference must not be null");
    Objects.requireNonNull(payerReference, "payerReference must not be null");
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(cancelledAt, "cancelledAt must not be null");
  }
}
