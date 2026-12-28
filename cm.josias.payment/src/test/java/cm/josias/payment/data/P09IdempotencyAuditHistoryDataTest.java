package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyConflictException;
import cm.josias.payment.domain.common.IdempotencyInProgressException;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class P09IdempotencyAuditHistoryDataTest extends AbstractPostgresDataTest {

  private static final ApplicationId APP_A = ApplicationId.of("APP-ALPHA");
  private static final ApplicationId APP_B = ApplicationId.of("APP-BETA");

  @Autowired private IdempotencyStore idempotencyStore;
  @Autowired private PaymentAuditLogger auditLogger;
  @Autowired private PaymentAuditQueryRepository auditQueryRepository;
  @Autowired private PaymentStatusHistoryRepository statusHistoryRepository;

  @Test
  void shouldAllowOnlyOneClaimUnderConcurrencyAndSupportReplayAndConflict() throws Exception {
    IdempotencyKey key = IdempotencyKey.of("race-key-1");
    Instant now = Instant.parse("2026-12-28T10:00:00Z");
    Instant expires = now.plusSeconds(3600);
    int workers = 4;
    CountDownLatch ready = new CountDownLatch(workers);
    CountDownLatch start = new CountDownLatch(1);
    AtomicInteger claimed = new AtomicInteger();
    AtomicInteger inProgress = new AtomicInteger();

    try (ExecutorService executor = Executors.newFixedThreadPool(workers)) {
      List<Future<Void>> futures = new ArrayList<>();
      for (int i = 0; i < workers; i++) {
        futures.add(
            executor.submit(
                () -> {
                  ready.countDown();
                  start.await(5, TimeUnit.SECONDS);
                  try {
                    IdempotencyStore.ClaimOutcome outcome =
                        idempotencyStore.claimOrLoad(
                            APP_A, "CREATE_REQUEST", key, "hash-same", now, expires);
                    if (outcome instanceof IdempotencyStore.ClaimOutcome.Claimed) {
                      claimed.incrementAndGet();
                    }
                  } catch (IdempotencyInProgressException ex) {
                    inProgress.incrementAndGet();
                  }
                  return null;
                }));
      }

      assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
      start.countDown();
      for (Future<Void> future : futures) {
        future.get(10, TimeUnit.SECONDS);
      }
    }

    assertThat(claimed.get()).isEqualTo(1);
    assertThat(inProgress.get()).isEqualTo(workers - 1);

    // Same key with mismatched payload hash -> conflict
    assertThatThrownBy(
            () ->
                idempotencyStore.claimOrLoad(
                    APP_A, "CREATE_REQUEST", key, "hash-different", now, expires))
        .isInstanceOf(IdempotencyConflictException.class);

    // Complete -> replay returns stored response
    idempotencyStore.markCompleted(
        APP_A, "CREATE_REQUEST", key, "req-42", "{\"id\":\"req-42\"}", now.plusSeconds(2));
    IdempotencyStore.ClaimOutcome replay =
        idempotencyStore.claimOrLoad(APP_A, "CREATE_REQUEST", key, "hash-same", now, expires);
    assertThat(replay)
        .isEqualTo(new IdempotencyStore.ClaimOutcome.Replay("req-42", "{\"id\":\"req-42\"}"));

    // Same key in another application or another operation claims independently
    assertThat(idempotencyStore.claimOrLoad(APP_B, "CREATE_REQUEST", key, "hash-b", now, expires))
        .isInstanceOf(IdempotencyStore.ClaimOutcome.Claimed.class);
    assertThat(
            idempotencyStore.claimOrLoad(APP_A, "INIT_TRANSACTION", key, "hash-tx", now, expires))
        .isInstanceOf(IdempotencyStore.ClaimOutcome.Claimed.class);

    // Release an in-progress claim removes it cleanly
    idempotencyStore.releaseClaim(APP_B, "CREATE_REQUEST", key);
    assertThat(idempotencyStore.claimOrLoad(APP_B, "CREATE_REQUEST", key, "hash-b2", now, expires))
        .isInstanceOf(IdempotencyStore.ClaimOutcome.Claimed.class);
  }

  @Test
  void shouldPersistAuditLogsAndEnforceStrictApplicationIsolation() {
    UUID idA = UUID.randomUUID();
    UUID idB = UUID.randomUUID();
    auditLogger.log(
        new PaymentAuditEntry(
            idA,
            APP_A,
            PaymentEntityType.PAYMENT_REQUEST,
            "req-a",
            "PAYMENT_REQUEST_CREATED",
            "USER-1",
            ActorType.CLIENT_APPLICATION,
            null,
            "OPEN",
            "init",
            null,
            "corr-a",
            null,
            Instant.parse("2026-12-28T10:00:00Z")));
    auditLogger.log(
        new PaymentAuditEntry(
            idB,
            APP_B,
            PaymentEntityType.PAYMENT_REQUEST,
            "req-b",
            "PAYMENT_REQUEST_CREATED",
            "USER-2",
            ActorType.CLIENT_APPLICATION,
            null,
            "OPEN",
            "init",
            null,
            "corr-b",
            null,
            Instant.parse("2026-12-28T10:01:00Z")));

    List<AuditLogView> alphaLogs =
        auditQueryRepository.findByApplication(APP_A, null, null, new PageSpec(0, 10));
    assertThat(alphaLogs).hasSize(1);
    assertThat(alphaLogs.getFirst().id()).isEqualTo(idA);

    assertThat(auditQueryRepository.findByIdAndApplication(idA, APP_A)).isPresent();
    assertThat(auditQueryRepository.findByIdAndApplication(idB, APP_A)).isEmpty();

    List<AuditLogView> adminLogs =
        auditQueryRepository.findAllForAdmin(null, null, null, new PageSpec(0, 10));
    assertThat(adminLogs).extracting(AuditLogView::id).containsExactly(idB, idA);
  }

  @Test
  void shouldAppendStatusHistoryInChronologicalOrderWithApplicationIsolation() {
    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            APP_A,
            PaymentEntityType.PAYMENT_TRANSACTION,
            "tx-1",
            "INITIATED",
            "PENDING",
            "PROVIDER_INIT",
            null,
            "waiting",
            "FLUTTERWAVE",
            Instant.parse("2026-12-28T10:00:00Z")));
    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            APP_A,
            PaymentEntityType.PAYMENT_TRANSACTION,
            "tx-1",
            "PENDING",
            "SUCCEEDED",
            "SERVER_VERIFY",
            "flw-evt-1",
            "verified",
            "FLUTTERWAVE",
            Instant.parse("2026-12-28T10:02:00Z")));

    List<StatusHistoryView> historyA =
        statusHistoryRepository.findByEntity(
            APP_A, PaymentEntityType.PAYMENT_TRANSACTION, "tx-1", new PageSpec(0, 10));
    assertThat(historyA)
        .extracting(StatusHistoryView::newStatus)
        .containsExactly("PENDING", "SUCCEEDED");

    List<StatusHistoryView> historyB =
        statusHistoryRepository.findByEntity(
            APP_B, PaymentEntityType.PAYMENT_TRANSACTION, "tx-1", new PageSpec(0, 10));
    assertThat(historyB).isEmpty();
  }
}
