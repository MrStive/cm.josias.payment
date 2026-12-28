package cm.josias.payment.application.usecase.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyConflictException;
import cm.josias.payment.domain.common.IdempotencyInProgressException;
import cm.josias.payment.domain.common.IdempotencyKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IdempotentOperationExecutorTest {

  private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");
  private static final IdempotencyKey KEY = IdempotencyKey.of("idem-001");

  @Mock private IdempotencyStore store;

  @Test
  void shouldProduceDistinctHashesForDistinctFramingAndNullVsEmpty() {
    assertThat(RequestPayloadHasher.sha256Of("ab", "c"))
        .isNotEqualTo(RequestPayloadHasher.sha256Of("a", "bc"));
    assertThat(RequestPayloadHasher.sha256Of((String) null))
        .isNotEqualTo(RequestPayloadHasher.sha256Of(""));
    assertThat(RequestPayloadHasher.sha256Of("100", "XAF"))
        .isEqualTo(RequestPayloadHasher.sha256Of("100", "XAF"));
  }

  @Test
  void shouldExecuteAndMarkCompletedOnFirstClaim() {
    IdempotentOperationExecutor executor =
        new IdempotentOperationExecutor(
            store, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofHours(24));
    String hash = RequestPayloadHasher.sha256Of("100000", "XAF");
    given(store.claimOrLoad(APP, "CREATE_REQUEST", KEY, hash, NOW, NOW.plus(Duration.ofHours(24))))
        .willReturn(new IdempotencyStore.ClaimOutcome.Claimed(UUID.randomUUID()));

    String response =
        executor.execute(
            APP,
            "CREATE_REQUEST",
            KEY,
            hash,
            () -> new IdempotentOperationExecutor.ExecutionOutcome<>("res-1", "serialized-ok"),
            v -> v,
            v -> v);

    assertThat(response).isEqualTo("serialized-ok");
    then(store).should().markCompleted(APP, "CREATE_REQUEST", KEY, "res-1", "serialized-ok", NOW);
  }

  @Test
  void shouldReplayWithoutExecutingActionOnDuplicateRequest() {
    IdempotentOperationExecutor executor =
        new IdempotentOperationExecutor(
            store, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofHours(24));
    String hash = RequestPayloadHasher.sha256Of("100000", "XAF");
    AtomicInteger executions = new AtomicInteger();
    given(store.claimOrLoad(APP, "CREATE_REQUEST", KEY, hash, NOW, NOW.plus(Duration.ofHours(24))))
        .willReturn(new IdempotencyStore.ClaimOutcome.Replay("res-1", "cached-response"));

    String response =
        executor.execute(
            APP,
            "CREATE_REQUEST",
            KEY,
            hash,
            () -> {
              executions.incrementAndGet();
              return new IdempotentOperationExecutor.ExecutionOutcome<>("res-2", "new");
            },
            v -> v,
            v -> v);

    assertThat(response).isEqualTo("cached-response");
    assertThat(executions.get()).isZero();
    then(store).should(never()).markCompleted(any(), any(), any(), any(), any(), any());
  }

  @Test
  void shouldPropagateConflictAndInProgressExceptions() {
    IdempotentOperationExecutor executor =
        new IdempotentOperationExecutor(
            store, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofHours(24));
    given(store.claimOrLoad(eq(APP), eq("CREATE_REQUEST"), eq(KEY), eq("hash-diff"), any(), any()))
        .willThrow(new IdempotencyConflictException());
    given(store.claimOrLoad(eq(APP), eq("CREATE_REQUEST"), eq(KEY), eq("hash-busy"), any(), any()))
        .willThrow(new IdempotencyInProgressException());

    assertThatThrownBy(
            () ->
                executor.execute(
                    APP,
                    "CREATE_REQUEST",
                    KEY,
                    "hash-diff",
                    () -> new IdempotentOperationExecutor.ExecutionOutcome<>("r", "x"),
                    v -> v,
                    v -> v))
        .isInstanceOf(IdempotencyConflictException.class);

    assertThatThrownBy(
            () ->
                executor.execute(
                    APP,
                    "CREATE_REQUEST",
                    KEY,
                    "hash-busy",
                    () -> new IdempotentOperationExecutor.ExecutionOutcome<>("r", "x"),
                    v -> v,
                    v -> v))
        .isInstanceOf(IdempotencyInProgressException.class);
  }
}
