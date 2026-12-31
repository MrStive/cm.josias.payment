package cm.josias.payment.application.usecase;

import cm.josias.payment.application.views.PaymentAttemptSummaryView;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class PaymentRequestMapping {

  private PaymentRequestMapping() {}

  static PaymentRequestView toView(PaymentRequest request) {
    return toView(request, List.of());
  }

  static PaymentRequestView toView(
      PaymentRequest request, List<PaymentAttemptSummaryView> attempts) {
    return new PaymentRequestView(
        request.getId().value(),
        request.getApplicationId().value(),
        request.getAmount().amount(),
        request.getAmount().currency().value(),
        request.getPayerReference().value(),
        request.getExternalReference().value(),
        request.getSourceSystem() == null ? null : request.getSourceSystem().value(),
        request.getDescription() == null ? null : request.getDescription().value(),
        request.getPreferredMethod() == null ? null : request.getPreferredMethod().name(),
        request.getReturnUrl(),
        request.getFeeBearer().name(),
        request.getSubaccountId() == null ? null : request.getSubaccountId().value(),
        request.getStatus().name(),
        request.getExpiresAt(),
        request.getCancelledAt(),
        request.getExpiredAt(),
        request.getCancellationReason(),
        request.getCreatedAt(),
        request.getUpdatedAt(),
        attempts);
  }

  @Nullable
  static PaymentMethod parsePreferredMethod(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return PaymentMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported preferredMethod: " + raw);
    }
  }

  static FeeBearer parseFeeBearer(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return FeeBearer.MERCHANT;
    }
    try {
      return FeeBearer.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported feeBearer: " + raw);
    }
  }

  @Nullable
  static PaymentRequestStatus parseStatus(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return PaymentRequestStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported payment request status: " + raw);
    }
  }
}
