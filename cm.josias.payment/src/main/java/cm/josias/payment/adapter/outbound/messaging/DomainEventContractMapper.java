package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.generated.payment.adapter.outbound.messaging.PaymentCancelledEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentExpiredEventDTO;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Maps domain events to the stable outbound DTOs generated from the event contract. */
public class DomainEventContractMapper {

  public Object toContractPayload(String type, Object event) {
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
