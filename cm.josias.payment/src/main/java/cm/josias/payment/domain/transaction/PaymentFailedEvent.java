package cm.josias.payment.domain.transaction;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.request.PaymentRequestId;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public record PaymentFailedEvent(
    PaymentRequestId paymentRequestId,
    PaymentTransactionId transactionId,
    ApplicationId applicationId,
    @Nullable String sourceSystem,
    String externalReference,
    String payerReference,
    Money amount,
    PaymentMethod paymentMethod,
    ProviderCode providerCode,
    @Nullable String providerReference,
    @Nullable String failureCode,
    @Nullable String failureReason,
    Instant failedAt) {

  public PaymentFailedEvent {
    Objects.requireNonNull(paymentRequestId, "paymentRequestId must not be null");
    Objects.requireNonNull(transactionId, "transactionId must not be null");
    Objects.requireNonNull(applicationId, "applicationId must not be null");
    Objects.requireNonNull(externalReference, "externalReference must not be null");
    Objects.requireNonNull(payerReference, "payerReference must not be null");
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(paymentMethod, "paymentMethod must not be null");
    Objects.requireNonNull(providerCode, "providerCode must not be null");
    Objects.requireNonNull(failedAt, "failedAt must not be null");
  }
}
