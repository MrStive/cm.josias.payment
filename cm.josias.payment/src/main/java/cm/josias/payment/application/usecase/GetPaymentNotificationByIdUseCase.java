package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.views.PaymentNotificationView;
import cm.josias.payment.domain.notification.PaymentNotificationId;
import java.util.Objects;
import java.util.UUID;

public class GetPaymentNotificationByIdUseCase {

  private final PaymentNotificationRepository notificationRepository;

  public GetPaymentNotificationByIdUseCase(PaymentNotificationRepository notificationRepository) {
    this.notificationRepository =
        Objects.requireNonNull(notificationRepository, "notificationRepository");
  }

  public PaymentNotificationView execute(UUID notificationId) {
    Objects.requireNonNull(notificationId, "notificationId must not be null");
    return PaymentNotificationMapping.toView(
        notificationRepository.load(PaymentNotificationId.of(notificationId)));
  }
}
