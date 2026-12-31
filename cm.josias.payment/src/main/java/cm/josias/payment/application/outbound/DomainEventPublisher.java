package cm.josias.payment.application.outbound;

import cm.josias.payment.domain.manual.PaymentRecordCancelledEvent;
import cm.josias.payment.domain.manual.PaymentRecordCorrectedEvent;
import cm.josias.payment.domain.manual.PaymentRecordedEvent;
import cm.josias.payment.domain.manual.PaymentRejectedEvent;
import cm.josias.payment.domain.manual.PaymentValidatedEvent;
import cm.josias.payment.domain.refund.RefundFailedEvent;
import cm.josias.payment.domain.refund.RefundSucceededEvent;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;

public interface DomainEventPublisher {

  void publishPaymentSucceeded(PaymentSucceededEvent event);

  void publishPaymentFailed(PaymentFailedEvent event);

  void publishPaymentCancelled(PaymentCancelledEvent event);

  void publishPaymentExpired(PaymentExpiredEvent event);

  void publishPaymentRecorded(PaymentRecordedEvent event);

  void publishPaymentValidated(PaymentValidatedEvent event);

  void publishPaymentRejected(PaymentRejectedEvent event);

  void publishPaymentRecordCorrected(PaymentRecordCorrectedEvent event);

  void publishPaymentRecordCancelled(PaymentRecordCancelledEvent event);

  void publishRefundSucceeded(RefundSucceededEvent event);

  void publishRefundFailed(RefundFailedEvent event);
}
