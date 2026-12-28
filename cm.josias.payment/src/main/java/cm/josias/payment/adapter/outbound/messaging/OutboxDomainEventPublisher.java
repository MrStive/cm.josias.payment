package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.generated.payment.adapter.outbound.messaging.DomainEventType;
import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.domain.demo.DemoCreatedEvent;
import cm.josias.payment.domain.demo.DemoDeletedEvent;
import cm.josias.payment.domain.demo.DemoUpdatedEvent;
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
    this.contractMapper = new DomainEventContractMapper(objectMapper);
  }

  private void enqueue(UUID aggregateId, String type, Object event) {
    try {
      UUID eventId = UUID.randomUUID();
      Instant occurredAt = Instant.now();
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
  public void publishDemoCreatedEvent(DemoCreatedEvent event) {
    enqueue(event.id().value(), "DEMO_CREATED", event);
    log.info("Demo created event queued: {}", event.id().value());
  }

  @Override
  public void publishDemoUpdatedEvent(DemoUpdatedEvent event) {
    enqueue(event.id().value(), "DEMO_UPDATED", event);
    log.info("Demo updated event queued: {}", event.id().value());
  }

  @Override
  public void publishDemoDeletedEvent(DemoDeletedEvent event) {
    enqueue(event.id().value(), "DEMO_DELETED", event);
    log.info("Demo deleted event queued: {}", event.id().value());
  }
}
