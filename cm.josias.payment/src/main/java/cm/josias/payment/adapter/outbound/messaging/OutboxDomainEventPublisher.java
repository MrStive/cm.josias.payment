package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.generated.payment.adapter.outbound.messaging.DomainEventType;
import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
public class OutboxDomainEventPublisher implements DomainEventPublisher {

  private final DomainEventOutbox outbox;
  private final ObjectMapper objectMapper;
  private final DomainEventContractMapper contractMapper;

  public OutboxDomainEventPublisher(DomainEventOutbox outbox, ObjectMapper objectMapper) {
    this.outbox = outbox;
    this.objectMapper = objectMapper;
    this.contractMapper = new DomainEventContractMapper();
  }

  private void enqueue(UUID aggregateId, String type, Object event, Instant occurredAt) {
    try {
      UUID eventId = UUID.randomUUID();
      var envelope =
          new EventEnvelope(
              eventId,
              DomainEventType.fromValue(type),
              aggregateId,
              occurredAt.toString(),
              contractMapper.toContractPayload(type, event));
      var serializedPayload = objectMapper.writeValueAsString(envelope);
      outbox.enqueue(eventId, type, aggregateId, serializedPayload, occurredAt);
    } catch (JacksonException exception) {
      throw new IllegalStateException("Unable to serialize domain event " + type, exception);
    }
  }

  public record EventEnvelope(
      UUID eventId,
      DomainEventType eventType,
      UUID aggregateId,
      String occurredAt,
      Object payload) {}

  @Override
  public void publishPaymentCancelled(PaymentCancelledEvent event) {
    enqueue(event.paymentRequestId().value(), "PaymentCancelled", event, event.cancelledAt());
    log.info("PaymentCancelled event queued for request {}", event.paymentRequestId().value());
  }

  @Override
  public void publishPaymentExpired(PaymentExpiredEvent event) {
    enqueue(event.paymentRequestId().value(), "PaymentExpired", event, event.expiredAt());
    log.info("PaymentExpired event queued for request {}", event.paymentRequestId().value());
  }
}
