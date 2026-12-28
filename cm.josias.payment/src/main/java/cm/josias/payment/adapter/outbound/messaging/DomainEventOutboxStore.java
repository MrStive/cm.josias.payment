package cm.josias.payment.adapter.outbound.messaging;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class DomainEventOutboxStore {

  private final JdbcTemplate jdbcTemplate;

  @Transactional
  public List<PendingEvent> claim(int limit, int leaseSeconds) {
    return jdbcTemplate.query(
        """
        WITH candidates AS (
          SELECT c_id
          FROM t_domain_event_outbox
          WHERE c_dead_lettered_at IS NULL
            AND c_next_retry_at <= CURRENT_TIMESTAMP
            AND (c_claimed_until IS NULL OR c_claimed_until < CURRENT_TIMESTAMP)
          ORDER BY c_next_retry_at, c_created_at, c_id
          LIMIT ? FOR UPDATE SKIP LOCKED
        )
        UPDATE t_domain_event_outbox event
        SET c_claimed_until = CURRENT_TIMESTAMP + (? * INTERVAL '1 second')
        FROM candidates
        WHERE event.c_id = candidates.c_id
        RETURNING event.c_id, event.c_event_type, event.c_aggregate_id, event.c_payload,
                  event.c_attempts
        """,
        (result, row) ->
            new PendingEvent(
                result.getObject("c_id", UUID.class),
                result.getString("c_event_type"),
                result.getObject("c_aggregate_id", UUID.class),
                result.getString("c_payload"),
                result.getInt("c_attempts")),
        limit,
        leaseSeconds);
  }

  @Transactional
  public void markPublished(UUID eventId) {
    jdbcTemplate.update("DELETE FROM t_domain_event_outbox WHERE c_id = ?", eventId);
  }

  @Transactional
  public void markFailed(UUID eventId, String error, int maxAttempts, Instant nextRetryAt) {
    jdbcTemplate.update(
        """
        UPDATE t_domain_event_outbox
        SET c_attempts = c_attempts + 1,
            c_last_error = ?,
            c_next_retry_at = ?,
            c_claimed_until = NULL,
            c_dead_lettered_at = CASE
              WHEN c_attempts + 1 >= ? THEN CURRENT_TIMESTAMP
              ELSE NULL
            END
        WHERE c_id = ?
        """,
        truncate(error, 2000),
        Timestamp.from(nextRetryAt),
        maxAttempts,
        eventId);
  }

  /**
   * Lists rows stuck in dead-letter state so operators can inspect or replay them in bounded
   * batches.
   */
  public List<DeadLetteredEvent> loadDeadLettered(int limit) {
    return jdbcTemplate.query(
        """
        SELECT c_id, c_event_type, c_aggregate_id, c_attempts, c_last_error, c_dead_lettered_at
        FROM t_domain_event_outbox
        WHERE c_dead_lettered_at IS NOT NULL
        ORDER BY c_dead_lettered_at, c_id
        LIMIT ?
        """,
        (result, row) ->
            new DeadLetteredEvent(
                result.getObject("c_id", UUID.class),
                result.getString("c_event_type"),
                result.getObject("c_aggregate_id", UUID.class),
                result.getInt("c_attempts"),
                result.getString("c_last_error"),
                result.getTimestamp("c_dead_lettered_at").toInstant()),
        limit);
  }

  private String truncate(String value, int maxLength) {
    if (value == null) {
      return "Unknown publication error";
    }
    return value.length() <= maxLength ? value : value.substring(0, maxLength);
  }

  public record PendingEvent(
      UUID id, String type, UUID aggregateId, String payload, int attempts) {}

  public record DeadLetteredEvent(
      UUID id,
      String type,
      UUID aggregateId,
      int attempts,
      String lastError,
      Instant deadLetteredAt) {}
}
