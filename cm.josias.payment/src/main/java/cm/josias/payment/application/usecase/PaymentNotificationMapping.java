package cm.josias.payment.application.usecase;

import cm.josias.payment.application.views.PaymentNotificationView;
import cm.josias.payment.application.views.WebhookAckView;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.notification.NotificationStatus;
import cm.josias.payment.domain.notification.PaymentNotification;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class PaymentNotificationMapping {

  private PaymentNotificationMapping() {}

  static PaymentNotificationView toView(PaymentNotification n) {
    return new PaymentNotificationView(
        n.getId().value(),
        n.getProviderCode().value(),
        n.getProviderEnvironment().name(),
        n.getProviderEventId(),
        n.getEventType(),
        n.getProviderTransactionId(),
        n.getProviderReference(),
        n.getInternalReference(),
        n.getTransactionId() == null ? null : n.getTransactionId().value(),
        n.getApplicationId() == null ? null : n.getApplicationId().value(),
        n.getReportedStatus(),
        n.getReportedAmount() == null ? null : n.getReportedAmount().amount(),
        n.getReportedAmount() == null ? null : n.getReportedAmount().currency().value(),
        n.isAuthenticated(),
        n.getStatus().name(),
        n.getFailureReason(),
        n.getAttempts(),
        n.getReceivedAt(),
        n.getProcessedAt(),
        n.getUpdatedAt());
  }

  static WebhookAckView toAckView(PaymentNotification n) {
    return new WebhookAckView(
        n.getId().value(),
        n.getProviderCode().value(),
        n.getStatus().name(),
        n.getTransactionId() == null ? null : n.getTransactionId().value(),
        n.getReceivedAt());
  }

  @Nullable
  static NotificationStatus parseOptionalStatus(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return NotificationStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported notification status: " + raw);
    }
  }
}
