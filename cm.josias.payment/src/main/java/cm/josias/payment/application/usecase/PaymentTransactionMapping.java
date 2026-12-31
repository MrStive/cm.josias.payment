package cm.josias.payment.application.usecase;

import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class PaymentTransactionMapping {

  private PaymentTransactionMapping() {}

  static PaymentTransactionView toView(PaymentTransaction tx) {
    return new PaymentTransactionView(
        tx.getId().value(),
        tx.getPaymentRequestId().value(),
        tx.getApplicationId().value(),
        tx.getInternalReference(),
        tx.getProviderCode().value(),
        tx.getProviderEnvironment().name(),
        tx.getProviderTransactionId(),
        tx.getProviderReference(),
        tx.getPaymentMethod().name(),
        tx.getAmount().amount(),
        tx.getAmount().currency().value(),
        tx.getProviderFeeAmount(),
        tx.getRedirectUrl(),
        tx.getStatus().name(),
        tx.isUncertain(),
        tx.getFailureCode(),
        tx.getFailureReason(),
        tx.getInitiatedAt(),
        tx.getConfirmedAt(),
        tx.getExpiresAt(),
        tx.getUpdatedAt());
  }

  static PaymentMethod parseElectronicMethod(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException("paymentMethod must not be blank");
    }
    PaymentMethod method;
    try {
      method = PaymentMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported paymentMethod: " + raw);
    }
    if (!PaymentTransaction.isElectronicMethod(method)) {
      throw new InvalidDomainValueException(
          "paymentMethod " + method + " is not an electronic payment method");
    }
    return method;
  }

  @Nullable
  static PaymentMethod parseOptionalMethod(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return PaymentMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported paymentMethod: " + raw);
    }
  }

  @Nullable
  static TransactionStatus parseOptionalStatus(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return TransactionStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported transaction status: " + raw);
    }
  }
}
