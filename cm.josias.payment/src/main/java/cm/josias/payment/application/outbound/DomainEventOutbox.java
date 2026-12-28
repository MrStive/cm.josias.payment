package cm.josias.payment.application.outbound;

import java.time.Instant;
import java.util.UUID;

/** Persistence port for events committed with the aggregate state they describe. */
public interface DomainEventOutbox {

  void enqueue(
      UUID eventId, String eventType, UUID aggregateId, String payload, Instant occurredAt);
}
