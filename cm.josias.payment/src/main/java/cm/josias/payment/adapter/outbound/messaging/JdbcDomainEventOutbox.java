package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.payment.application.outbound.DomainEventOutbox;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

@RequiredArgsConstructor
public class JdbcDomainEventOutbox implements DomainEventOutbox {

  private static final String INSERT =
      """
      INSERT INTO t_domain_event_outbox
        (c_id, c_event_type, c_aggregate_id, c_payload, c_created_at, c_attempts, c_next_retry_at)
      VALUES (?, ?, ?, ?, ?, 0, ?)
      """;

  private final JdbcTemplate jdbcTemplate;

  @Override
  public void enqueue(
      UUID eventId, String eventType, UUID aggregateId, String payload, Instant occurredAt) {
    Timestamp timestamp = Timestamp.from(occurredAt);
    jdbcTemplate.update(INSERT, eventId, eventType, aggregateId, payload, timestamp, timestamp);
  }
}
