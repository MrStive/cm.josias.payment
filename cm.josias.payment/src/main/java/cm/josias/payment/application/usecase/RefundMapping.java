package cm.josias.payment.application.usecase;

import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundExecutionMode;
import cm.josias.payment.domain.refund.RefundStatus;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class RefundMapping {

  private RefundMapping() {}

  static RefundView toView(Refund r) {
    return new RefundView(
        r.getId().value(),
        r.getApplicationId().value(),
        r.getOriginalPaymentType().name(),
        r.getOriginalPaymentId(),
        r.getInternalReference(),
        r.getExecutionMode().name(),
        r.getRefundMethod().name(),
        r.getProviderCode() == null ? null : r.getProviderCode().value(),
        r.getProviderEnvironment() == null ? null : r.getProviderEnvironment().name(),
        r.getProviderRefundId(),
        r.getAmount().amount(),
        r.getAmount().currency().value(),
        r.getReason().value(),
        r.getRequestedBy().value(),
        r.getStatus().name(),
        r.isUncertain(),
        r.getFailureCode(),
        r.getFailureReason(),
        r.getRequestedAt(),
        r.getConfirmedAt(),
        r.getUpdatedAt());
  }

  static PaymentMethod parseMethod(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException("refundMethod must not be blank");
    }
    try {
      return PaymentMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported refundMethod: " + raw);
    }
  }

  static PaymentEntityType parseOriginalPaymentType(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException("originalPaymentType must not be blank");
    }
    PaymentEntityType type;
    try {
      type = PaymentEntityType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported originalPaymentType: " + raw);
    }
    if (type != PaymentEntityType.PAYMENT_TRANSACTION && type != PaymentEntityType.MANUAL_PAYMENT) {
      throw new InvalidDomainValueException(
          "originalPaymentType must be PAYMENT_TRANSACTION or MANUAL_PAYMENT");
    }
    return type;
  }

  @Nullable
  static RefundStatus parseOptionalStatus(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return RefundStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported refund status: " + raw);
    }
  }

  @Nullable
  static RefundExecutionMode parseOptionalMode(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return RefundExecutionMode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported executionMode: " + raw);
    }
  }
}
