package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentNotificationView;
import cm.josias.payment.domain.notification.NotificationStatus;
import cm.josias.payment.domain.provider.ProviderCode;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public class ListPaymentNotificationsUseCase {

  private final PaymentNotificationRepository notificationRepository;

  public ListPaymentNotificationsUseCase(PaymentNotificationRepository notificationRepository) {
    this.notificationRepository =
        Objects.requireNonNull(notificationRepository, "notificationRepository");
  }

  public List<PaymentNotificationView> execute(
      @Nullable String rawProviderCode, @Nullable String rawStatus, int page, int size) {
    ProviderCode providerCode =
        rawProviderCode == null || rawProviderCode.isBlank()
            ? null
            : ProviderCode.of(rawProviderCode);
    NotificationStatus status = PaymentNotificationMapping.parseOptionalStatus(rawStatus);
    return notificationRepository.findAll(providerCode, status, PageSpec.of(page, size));
  }
}
