package cm.josias.payment.application.outbound;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Persistent idempotency store scoped by {@code (applicationId, operation, idempotencyKey)}. */
public interface IdempotencyStore {

  ClaimOutcome claimOrLoad(
      ApplicationId applicationId,
      String operation,
      IdempotencyKey key,
      String requestHash,
      Instant now,
      Instant expiresAt);

  void markCompleted(
      ApplicationId applicationId,
      String operation,
      IdempotencyKey key,
      @Nullable String resourceId,
      String responsePayload,
      Instant completedAt);

  void releaseClaim(ApplicationId applicationId, String operation, IdempotencyKey key);

  sealed interface ClaimOutcome permits ClaimOutcome.Claimed, ClaimOutcome.Replay {

    record Claimed(UUID recordId) implements ClaimOutcome {}

    record Replay(@Nullable String resourceId, String responsePayload) implements ClaimOutcome {}
  }
}
