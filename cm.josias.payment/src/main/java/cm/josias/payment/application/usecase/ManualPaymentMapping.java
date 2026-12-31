package cm.josias.payment.application.usecase;

import cm.josias.payment.application.views.ManualPaymentReceiptView;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class ManualPaymentMapping {

  private ManualPaymentMapping() {}

  static ManualPaymentView toView(ManualPayment mp) {
    return new ManualPaymentView(
        mp.getId().value(),
        mp.getApplicationId().value(),
        mp.getAmount().amount(),
        mp.getAmount().currency().value(),
        mp.getPaymentMethod().name(),
        mp.getPayerReference().value(),
        mp.getExternalReference().value(),
        mp.getSourceSystem() == null ? null : mp.getSourceSystem().value(),
        mp.getExternalTransferReference() == null
            ? null
            : mp.getExternalTransferReference().value(),
        mp.getRecordedBy().value(),
        mp.getReceivedAt(),
        mp.getRecordedAt(),
        mp.getDescription() == null ? null : mp.getDescription().value(),
        mp.getStatus().name(),
        mp.isPotentialDuplicate(),
        mp.getDuplicateWarning(),
        mp.getValidatedBy() == null ? null : mp.getValidatedBy().value(),
        mp.getValidatedAt(),
        mp.getRejectedBy() == null ? null : mp.getRejectedBy().value(),
        mp.getRejectedAt(),
        mp.getRejectionReason() == null ? null : mp.getRejectionReason().value(),
        mp.getCancelledBy() == null ? null : mp.getCancelledBy().value(),
        mp.getCancelledAt(),
        mp.getCancellationReason() == null ? null : mp.getCancellationReason().value(),
        mp.getUpdatedAt());
  }

  static ManualPaymentReceiptView toReceiptView(ManualPayment mp) {
    return new ManualPaymentReceiptView(
        mp.getId().value(),
        mp.getApplicationId().value(),
        mp.getExternalReference().value(),
        mp.getExternalTransferReference() == null
            ? null
            : mp.getExternalTransferReference().value(),
        mp.getPayerReference().value(),
        mp.getPaymentMethod().name(),
        mp.getAmount().amount(),
        mp.getAmount().currency().value(),
        mp.getStatus().name(),
        mp.getRecordedBy().value(),
        mp.getReceivedAt(),
        mp.getRecordedAt(),
        mp.getValidatedAt());
  }

  static PaymentMethod parseManualMethod(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException("paymentMethod must not be blank");
    }
    PaymentMethod method;
    try {
      method = PaymentMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported paymentMethod: " + raw);
    }
    if (!ManualPayment.isManualMethod(method)) {
      throw new InvalidDomainValueException(
          "paymentMethod " + method + " is not allowed for manual payments");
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
  static ManualPaymentStatus parseOptionalStatus(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return ManualPaymentStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported manual payment status: " + raw);
    }
  }
}
