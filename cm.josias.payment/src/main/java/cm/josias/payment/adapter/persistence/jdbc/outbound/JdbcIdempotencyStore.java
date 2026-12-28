package cm.josias.payment.adapter.persistence.jdbc.outbound;

import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyConflictException;
import cm.josias.payment.domain.common.IdempotencyInProgressException;
import cm.josias.payment.domain.common.IdempotencyKey;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/** PostgreSQL JDBC implementation of {@link IdempotencyStore} using {@code ON CONFLICT}. */
@RequiredArgsConstructor
public class JdbcIdempotencyStore implements IdempotencyStore {

  private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
  private static final String STATUS_COMPLETED = "COMPLETED";

  private static final String INSERT_CLAIM =
      """
      INSERT INTO t_idempotency_key (
        c_id, c_application_id, c_operation, c_idempotency_key,
        c_request_hash, c_status, c_created_at, c_expires_at
      )
      VALUES (?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT (c_application_id, c_operation, c_idempotency_key) DO NOTHING
      """;

  private static final String SELECT_EXISTING =
      """
      SELECT c_request_hash, c_status, c_resource_id, c_response_payload
      FROM t_idempotency_key
      WHERE c_application_id = ? AND c_operation = ? AND c_idempotency_key = ?
      """;

  private static final String MARK_COMPLETED =
      """
      UPDATE t_idempotency_key
      SET c_status = ?, c_resource_id = ?, c_response_payload = ?, c_completed_at = ?
      WHERE c_application_id = ? AND c_operation = ? AND c_idempotency_key = ?
      """;

  private static final String RELEASE_CLAIM =
      """
      DELETE FROM t_idempotency_key
      WHERE c_application_id = ? AND c_operation = ? AND c_idempotency_key = ?
        AND c_status = ?
      """;

  private final JdbcTemplate jdbcTemplate;

  @Override
  public ClaimOutcome claimOrLoad(
      ApplicationId applicationId,
      String operation,
      IdempotencyKey key,
      String requestHash,
      Instant now,
      Instant expiresAt) {
    UUID recordId = UUID.randomUUID();
    int inserted =
        jdbcTemplate.update(
            INSERT_CLAIM,
            recordId,
            applicationId.value(),
            operation,
            key.value(),
            requestHash,
            STATUS_IN_PROGRESS,
            Timestamp.from(now),
            Timestamp.from(expiresAt));
    if (inserted > 0) {
      return new ClaimOutcome.Claimed(recordId);
    }

    List<ExistingRecord> existing =
        jdbcTemplate.query(
            SELECT_EXISTING,
            (rs, rowNum) ->
                new ExistingRecord(
                    rs.getString("c_request_hash"),
                    rs.getString("c_status"),
                    rs.getString("c_resource_id"),
                    rs.getString("c_response_payload")),
            applicationId.value(),
            operation,
            key.value());
    if (existing.isEmpty()) {
      throw new IdempotencyInProgressException(
          "idempotency record disappeared concurrently; retry request");
    }

    ExistingRecord record = existing.getFirst();
    if (!requestHash.equals(record.requestHash())) {
      throw new IdempotencyConflictException();
    }
    if (STATUS_COMPLETED.equals(record.status()) && record.responsePayload() != null) {
      return new ClaimOutcome.Replay(record.resourceId(), record.responsePayload());
    }
    throw new IdempotencyInProgressException();
  }

  @Override
  public void markCompleted(
      ApplicationId applicationId,
      String operation,
      IdempotencyKey key,
      @Nullable String resourceId,
      String responsePayload,
      Instant completedAt) {
    jdbcTemplate.update(
        MARK_COMPLETED,
        STATUS_COMPLETED,
        resourceId,
        responsePayload,
        Timestamp.from(completedAt),
        applicationId.value(),
        operation,
        key.value());
  }

  @Override
  public void releaseClaim(ApplicationId applicationId, String operation, IdempotencyKey key) {
    jdbcTemplate.update(
        RELEASE_CLAIM, applicationId.value(), operation, key.value(), STATUS_IN_PROGRESS);
  }

  private record ExistingRecord(
      String requestHash,
      String status,
      @Nullable String resourceId,
      @Nullable String responsePayload) {}
}
