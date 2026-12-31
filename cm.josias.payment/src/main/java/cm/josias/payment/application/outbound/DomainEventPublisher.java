package cm.josias.payment.application.outbound;

import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;

public interface DomainEventPublisher {

  void publishPaymentSucceeded(PaymentSucceededEvent event);

  void publishPaymentFailed(PaymentFailedEvent event);

  void publishPaymentCancelled(PaymentCancelledEvent event);

  void publishPaymentExpired(PaymentExpiredEvent event);
}
