package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.NotificationApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentNotificationDTO;
import cm.josias.payment.application.usecase.GetPaymentNotificationByIdUseCase;
import cm.josias.payment.application.usecase.ListPaymentNotificationsUseCase;
import cm.josias.payment.application.usecase.ReplayPaymentNotificationUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Thin admin REST adapter for provider notification consultation and replay (P06). */
@RestController
@RequiredArgsConstructor
public class NotificationController implements NotificationApi {

  private final ListPaymentNotificationsUseCase listUseCase;
  private final GetPaymentNotificationByIdUseCase getByIdUseCase;
  private final ReplayPaymentNotificationUseCase replayUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<List<PaymentNotificationDTO>> listPaymentNotifications(
      String providerCode, String status, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<PaymentNotificationDTO> body =
        listUseCase.execute(providerCode, status, pageSpec.page(), pageSpec.size()).stream()
            .map(restMapper::toNotificationDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<PaymentNotificationDTO> getPaymentNotificationById(UUID notificationId) {
    return ResponseEntity.ok(restMapper.toNotificationDto(getByIdUseCase.execute(notificationId)));
  }

  @Override
  public ResponseEntity<PaymentNotificationDTO> replayPaymentNotification(UUID notificationId) {
    return ResponseEntity.ok(restMapper.toNotificationDto(replayUseCase.execute(notificationId)));
  }
}
