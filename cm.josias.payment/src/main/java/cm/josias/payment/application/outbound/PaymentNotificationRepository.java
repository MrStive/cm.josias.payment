package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentNotificationView;
import cm.josias.payment.domain.notification.NotificationStatus;
import cm.josias.payment.domain.notification.PaymentNotification;
import cm.josias.payment.domain.notification.PaymentNotificationId;
import cm.josias.payment.domain.provider.ProviderCode;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface PaymentNotificationRepository {

  void insert(PaymentNotification notification);

  /**
   * Updates the stored notification. Implementations must throw {@link
   * DuplicateProviderEventException} if {@code uk_payment_notif_provider_event} is violated.
   */
  void update(PaymentNotification notification);

  Optional<PaymentNotification> findById(PaymentNotificationId id);

  PaymentNotification load(PaymentNotificationId id);

  boolean existsActiveOrProcessedEvent(
      ProviderCode providerCode, String providerEventId, PaymentNotificationId excludeId);

  List<PaymentNotificationView> findAll(
      @Nullable ProviderCode providerCode, @Nullable NotificationStatus status, PageSpec page);

  class DuplicateProviderEventException extends RuntimeException {
    public DuplicateProviderEventException(String message, Throwable cause) {
      super(message, cause);
    }
  }
}
