package cm.josias.payment.application.outbound;

import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;

public interface DomainEventPublisher {

  void publishPaymentCancelled(PaymentCancelledEvent event);

  void publishPaymentExpired(PaymentExpiredEvent event);
}
