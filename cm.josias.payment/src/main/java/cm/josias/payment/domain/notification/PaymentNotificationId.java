package cm.josias.payment.domain.notification;

import java.util.Objects;
import java.util.UUID;

public record PaymentNotificationId(UUID value) {

  public PaymentNotificationId {
    Objects.requireNonNull(value, "paymentNotificationId must not be null");
  }

  public static PaymentNotificationId of(UUID value) {
    return new PaymentNotificationId(value);
  }
}
