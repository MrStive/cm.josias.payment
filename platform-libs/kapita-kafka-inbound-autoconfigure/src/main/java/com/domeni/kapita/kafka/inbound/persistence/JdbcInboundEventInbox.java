package com.domeni.kapita.kafka.inbound.persistence;

import com.domeni.kapita.kafka.inbound.InboxFailureOutcome;
import com.domeni.kapita.kafka.inbound.InboundEventInbox;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public class JdbcInboundEventInbox implements InboundEventInbox {

  private static final int MAX_ERROR_LENGTH = 2000;

  private final JdbcTemplate jdbcTemplate;
  private final int maxAttempts;

  public JdbcInboundEventInbox(JdbcTemplate jdbcTemplate, int maxAttempts) {
    if (maxAttempts < 1) {
      throw new IllegalArgumentException("maxAttempts must be at least 1");
    }
    this.jdbcTemplate = jdbcTemplate;
    this.maxAttempts = maxAttempts;
  }

  @Override
  public boolean markProcessingIfNew(String eventId, String eventType, String payloadHash) {
    int inserted =
        jdbcTemplate.update(
            """
            INSERT INTO t_inbox_event (
              c_id, c_type, c_status, c_payload_hash, c_attempts, c_created_at
            )
            VALUES (?, ?, 'PROCESSING', ?, 0, CURRENT_TIMESTAMP)
            ON CONFLICT (c_id) DO NOTHING
            """,
            eventId,
            eventType,
            payloadHash);
    if (inserted > 0) {
      return true;
    }

    int claimed =
        jdbcTemplate.update(
            """
            UPDATE t_inbox_event
            SET c_status = 'PROCESSING'
            WHERE c_id = ? AND c_status = 'FAILED'
            """,
            eventId);
    return claimed > 0;
  }

  @Override
  public void markProcessed(String eventId) {
    jdbcTemplate.update(
        """
        UPDATE t_inbox_event
        SET c_status = 'PROCESSED', c_processed_at = CURRENT_TIMESTAMP
        WHERE c_id = ? AND c_status = 'PROCESSING'
        """,
        eventId);
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public InboxFailureOutcome recordFailure(
      String eventId, String eventType, String payloadHash, String error) {
    List<String> statuses =
        jdbcTemplate.query(
            """
            INSERT INTO t_inbox_event (
              c_id, c_type, c_status, c_payload_hash, c_attempts, c_last_error, c_created_at
            )
            VALUES (
              ?, ?,
              CASE WHEN ? <= 1 THEN 'QUARANTINED' ELSE 'FAILED' END,
              ?, 1, ?, CURRENT_TIMESTAMP
            )
            ON CONFLICT (c_id) DO UPDATE
            SET c_attempts = t_inbox_event.c_attempts + 1,
                c_last_error = EXCLUDED.c_last_error,
                c_status = CASE
                  WHEN t_inbox_event.c_attempts + 1 >= ? THEN 'QUARANTINED'
                  ELSE 'FAILED'
                END
            WHERE t_inbox_event.c_status = 'FAILED'
            RETURNING c_status
            """,
            (resultSet, rowNum) -> resultSet.getString(1),
            eventId,
            eventType,
            maxAttempts,
            payloadHash,
            truncate(error),
            maxAttempts);
    if (statuses.isEmpty()) {
      return InboxFailureOutcome.QUARANTINED;
    }
    return InboxEventStatus.QUARANTINED.name().equals(statuses.getFirst())
        ? InboxFailureOutcome.QUARANTINED
        : InboxFailureOutcome.RETRYABLE;
  }

  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void quarantine(String eventId, String eventType, String payloadHash, String error) {
    jdbcTemplate.update(
        """
        INSERT INTO t_inbox_event (
          c_id, c_type, c_status, c_payload_hash, c_attempts, c_last_error, c_created_at
        )
        VALUES (?, ?, 'QUARANTINED', ?, 1, ?, CURRENT_TIMESTAMP)
        ON CONFLICT (c_id) DO NOTHING
        """,
        eventId,
        eventType,
        payloadHash,
        truncate(error));
  }

  private static String truncate(String value) {
    if (value == null) {
      return null;
    }
    if (value.length() <= MAX_ERROR_LENGTH) {
      return value;
    }
    return value.substring(0, MAX_ERROR_LENGTH);
  }
}
