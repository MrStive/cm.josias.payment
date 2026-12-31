package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.generated.payment.adapter.outbound.messaging.PaymentCancelledEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentExpiredEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentFailedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentSucceededEventDTO;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Maps domain events to the stable outbound DTOs generated from the event contract. */
public class DomainEventContractMapper {

  public Object toContractPayload(String type, Object event) {
    if (event instanceof PaymentSucceededEvent e) {
      return new PaymentSucceededEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .paymentMethod(e.paymentMethod().name())
          .provider(e.providerCode().value())
          .providerReference(e.providerReference())
          .providerFeeAmount(e.providerFeeAmount())
          .confirmedAt(toUtcLocalDateTime(e.confirmedAt()));
    }
    if (event instanceof PaymentFailedEvent e) {
      return new PaymentFailedEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .paymentMethod(e.paymentMethod().name())
          .provider(e.providerCode().value())
          .providerReference(e.providerReference())
          .failureCode(e.failureCode())
          .failureReason(e.failureReason())
          .failedAt(toUtcLocalDateTime(e.failedAt()));
    }
    if (event instanceof PaymentCancelledEvent e) {
      return new PaymentCancelledEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .reason(e.reason())
          .cancelledAt(toUtcLocalDateTime(e.cancelledAt()));
    }
    if (event instanceof PaymentExpiredEvent e) {
      return new PaymentExpiredEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .reason(e.reason())
          .expiredAt(toUtcLocalDateTime(e.expiredAt()));
    }
    throw new IllegalArgumentException("Unsupported domain event type: " + type);
  }

  private static LocalDateTime toUtcLocalDateTime(Instant instant) {
    return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }
}
