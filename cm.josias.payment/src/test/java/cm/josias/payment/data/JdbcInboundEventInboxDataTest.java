package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.domeni.kapita.kafka.inbound.InboundEventInbox;
import com.domeni.kapita.kafka.inbound.InboundEventProcessor;
import com.domeni.kapita.kafka.inbound.InboxFailureOutcome;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class JdbcInboundEventInboxDataTest extends AbstractPostgresDataTest {

  @Autowired private InboundEventInbox inboundEventInbox;
  @Autowired private InboundEventProcessor inboundEventProcessor;

  @Test
  void shouldIgnoreDuplicateEventIdViaOnConflictDoNothing() {
    AtomicInteger invocations = new AtomicInteger();

    boolean first =
        inboundEventProcessor.process(
            "evt-dup-1", "PaymentRequestCancelRequested", "hash-1", invocations::incrementAndGet);
    boolean second =
        inboundEventProcessor.process(
            "evt-dup-1", "PaymentRequestCancelRequested", "hash-1", invocations::incrementAndGet);

    assertThat(first).isTrue();
    assertThat(second).isFalse();
    assertThat(invocations.get()).isEqualTo(1);

    Integer count =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM t_inbox_event WHERE c_id = ?", Integer.class, "evt-dup-1");
    String status =
        jdbcTemplate.queryForObject(
            "SELECT c_status FROM t_inbox_event WHERE c_id = ?", String.class, "evt-dup-1");
    assertThat(count).isEqualTo(1);
    assertThat(status).isEqualTo("PROCESSED");
  }

  @Test
  void shouldAllowOnlyOneConcurrentConsumerToProcessSameEventId() throws Exception {
    int workers = 4;
    AtomicInteger handlerExecutions = new AtomicInteger();
    CountDownLatch ready = new CountDownLatch(workers);
    CountDownLatch start = new CountDownLatch(1);

    try (ExecutorService executor = Executors.newFixedThreadPool(workers)) {
      List<Future<Boolean>> futures = new java.util.ArrayList<>();
      for (int i = 0; i < workers; i++) {
        futures.add(
            executor.submit(
                () -> {
                  ready.countDown();
                  start.await(5, TimeUnit.SECONDS);
                  return inboundEventProcessor.process(
                      "evt-race-1",
                      "PaymentRequestCancelRequested",
                      "hash-race",
                      handlerExecutions::incrementAndGet);
                }));
      }

      assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
      start.countDown();

      int processedCount = 0;
      for (Future<Boolean> future : futures) {
        if (Boolean.TRUE.equals(future.get(10, TimeUnit.SECONDS))) {
          processedCount++;
        }
      }

      assertThat(processedCount).isEqualTo(1);
      assertThat(handlerExecutions.get()).isEqualTo(1);

      Integer rows =
          jdbcTemplate.queryForObject(
              "SELECT COUNT(*) FROM t_inbox_event WHERE c_id = ?", Integer.class, "evt-race-1");
      assertThat(rows).isEqualTo(1);
    }
  }

  @Test
  void shouldIncrementAttemptsWithoutLeavingOrphanProcessingRowOnFailure() {
    String eventId = "evt-fail-1";

    assertThatThrownBy(
            () ->
                inboundEventProcessor.process(
                    eventId,
                    "PaymentRequestCancelRequested",
                    "hash-fail",
                    () -> {
                      throw new IllegalStateException("boom");
                    }))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("boom");

    // Outer transaction rolled back PROCESSING row; recordFailure records FAILED in REQUIRES_NEW
    Integer processingCount =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM t_inbox_event WHERE c_id = ? AND c_status = 'PROCESSING'",
            Integer.class,
            eventId);
    assertThat(processingCount).isZero();

    InboxFailureOutcome outcome1 =
        inboundEventInbox.recordFailure(
            eventId, "PaymentRequestCancelRequested", "hash-fail", "boom-1");
    assertThat(outcome1).isEqualTo(InboxFailureOutcome.RETRYABLE);

    var afterFailure1 =
        jdbcTemplate.queryForMap(
            "SELECT c_status, c_attempts, c_last_error FROM t_inbox_event WHERE c_id = ?", eventId);
    assertThat(afterFailure1.get("c_status")).isEqualTo("FAILED");
    assertThat(afterFailure1.get("c_attempts")).isEqualTo(1);
    assertThat(afterFailure1.get("c_last_error")).isEqualTo("boom-1");

    // Retry fails -> attempt 2
    InboxFailureOutcome outcome2 =
        inboundEventInbox.recordFailure(
            eventId, "PaymentRequestCancelRequested", "hash-fail", "boom-2");
    assertThat(outcome2).isEqualTo(InboxFailureOutcome.RETRYABLE);

    // Retry fails -> attempt 3 (max-attempts=3 in application-data.yml) -> QUARANTINED
    InboxFailureOutcome outcome3 =
        inboundEventInbox.recordFailure(
            eventId, "PaymentRequestCancelRequested", "hash-fail", "boom-3");
    assertThat(outcome3).isEqualTo(InboxFailureOutcome.QUARANTINED);

    var afterFailure3 =
        jdbcTemplate.queryForMap(
            "SELECT c_status, c_attempts, c_last_error FROM t_inbox_event WHERE c_id = ?", eventId);
    assertThat(afterFailure3.get("c_status")).isEqualTo("QUARANTINED");
    assertThat(afterFailure3.get("c_attempts")).isEqualTo(3);
    assertThat(afterFailure3.get("c_last_error")).isEqualTo("boom-3");
  }

  @Test
  void shouldQuarantineInvalidEventDirectly() {
    inboundEventInbox.quarantine(
        "evt-invalid-1", "UNKNOWN_EVENT", "hash-invalid", "unsupported event type");

    var row =
        jdbcTemplate.queryForMap(
            "SELECT c_status, c_attempts, c_last_error FROM t_inbox_event WHERE c_id = ?",
            "evt-invalid-1");
    assertThat(row.get("c_status")).isEqualTo("QUARANTINED");
    assertThat(row.get("c_attempts")).isEqualTo(1);
    assertThat(row.get("c_last_error")).isEqualTo("unsupported event type");
  }
}
