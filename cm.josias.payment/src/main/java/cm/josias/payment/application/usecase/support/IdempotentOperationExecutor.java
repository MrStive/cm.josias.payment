package cm.josias.payment.application.usecase.support;

import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/** Coordinates persistent idempotency claiming, replay, and completion for mutating use cases. */
public class IdempotentOperationExecutor {

  private final IdempotencyStore idempotencyStore;
  private final Clock clock;
  private final Duration ttl;

  public IdempotentOperationExecutor(IdempotencyStore idempotencyStore, Clock clock, Duration ttl) {
    this.idempotencyStore = Objects.requireNonNull(idempotencyStore, "idempotencyStore");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.ttl = Objects.requireNonNull(ttl, "ttl");
    if (ttl.isZero() || ttl.isNegative()) {
      throw new IllegalArgumentException("idempotency ttl must be strictly positive");
    }
  }

  public <R> R execute(
      ApplicationId applicationId,
      String operation,
      IdempotencyKey key,
      String requestHash,
      Supplier<ExecutionOutcome<R>> action,
      Function<R, String> serializer,
      Function<String, R> deserializer) {
    Instant now = clock.instant();
    IdempotencyStore.ClaimOutcome outcome =
        idempotencyStore.claimOrLoad(
            applicationId, operation, key, requestHash, now, now.plus(ttl));

    if (outcome instanceof IdempotencyStore.ClaimOutcome.Replay replay) {
      return deserializer.apply(replay.responsePayload());
    }

    ExecutionOutcome<R> result = action.get();
    idempotencyStore.markCompleted(
        applicationId,
        operation,
        key,
        result.resourceId(),
        serializer.apply(result.response()),
        clock.instant());
    return result.response();
  }

  public record ExecutionOutcome<R>(@Nullable String resourceId, R response) {}
}
