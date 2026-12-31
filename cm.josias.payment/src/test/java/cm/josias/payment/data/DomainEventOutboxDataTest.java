package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cm.josias.payment.adapter.outbound.messaging.DomainEventOutboxRelay;
import cm.josias.payment.adapter.outbound.messaging.DomainEventOutboxStore;
import cm.josias.payment.adapter.outbound.messaging.JdbcDomainEventOutbox;
import cm.josias.payment.config.PaymentProperties;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class DomainEventOutboxDataTest extends AbstractPostgresDataTest {

  @Autowired private JdbcDomainEventOutbox outbox;
  @Autowired private DomainEventOutboxStore outboxStore;

  @Test
  void shouldClaimDisjointBatchesUnderConcurrency() throws Exception {
    for (int i = 0; i < 4; i++) {
      outbox.enqueue(
          UUID.randomUUID(),
          "PaymentCancelled",
          UUID.randomUUID(),
          "{\"idx\":" + i + "}",
          Instant.now().minusSeconds(10 - i));
    }

    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch start = new CountDownLatch(1);
    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      Future<List<DomainEventOutboxStore.PendingEvent>> f1 =
          executor.submit(
              () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return outboxStore.claim(2, 60);
              });
      Future<List<DomainEventOutboxStore.PendingEvent>> f2 =
          executor.submit(
              () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return outboxStore.claim(2, 60);
              });

      assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
      start.countDown();

      List<DomainEventOutboxStore.PendingEvent> batch1 = f1.get(10, TimeUnit.SECONDS);
      List<DomainEventOutboxStore.PendingEvent> batch2 = f2.get(10, TimeUnit.SECONDS);

      Set<UUID> ids1 = new HashSet<>();
      batch1.forEach(event -> ids1.add(event.id()));
      Set<UUID> ids2 = new HashSet<>();
      batch2.forEach(event -> ids2.add(event.id()));

      assertThat(ids1).doesNotContainAnyElementsOf(ids2);
      Set<UUID> all = new HashSet<>(ids1);
      all.addAll(ids2);
      assertThat(all).hasSize(4);
    }
  }

  @Test
  @SuppressWarnings("unchecked")
  void shouldPublishAndDeleteOutboxEventOnSuccess() {
    UUID eventId = UUID.randomUUID();
    UUID aggregateId = UUID.randomUUID();
    String payload = "{\"eventId\":\"" + eventId + "\"}";
    outbox.enqueue(eventId, "PaymentCancelled", aggregateId, payload, Instant.now());

    KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    SendResult<String, String> sendResult = mock(SendResult.class);
    given(kafkaTemplate.send(anyString(), anyString(), anyString()))
        .willReturn(CompletableFuture.completedFuture(sendResult));

    DomainEventOutboxRelay relay =
        new DomainEventOutboxRelay(outboxStore, kafkaTemplate, propertiesWithMaxAttempts(2));

    relay.publishPendingEvents();

    verify(kafkaTemplate).send("payment.domain.events", aggregateId.toString(), payload);
    Integer remaining =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM t_domain_event_outbox WHERE c_id = ?", Integer.class, eventId);
    assertThat(remaining).isZero();
  }

  @Test
  @SuppressWarnings("unchecked")
  void shouldScheduleBackoffRetryAndRecoverOnSubsequentSuccess() {
    UUID eventId = UUID.randomUUID();
    UUID aggregateId = UUID.randomUUID();
    outbox.enqueue(eventId, "PaymentExpired", aggregateId, "{\"ok\":true}", Instant.now());

    KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
    failedFuture.completeExceptionally(new RuntimeException("broker down"));
    SendResult<String, String> sendResult = mock(SendResult.class);
    given(kafkaTemplate.send(anyString(), anyString(), anyString()))
        .willReturn(failedFuture)
        .willReturn(CompletableFuture.completedFuture(sendResult));

    DomainEventOutboxRelay relay =
        new DomainEventOutboxRelay(outboxStore, kafkaTemplate, propertiesWithMaxAttempts(3));

    relay.publishPendingEvents();

    var row =
        jdbcTemplate.queryForMap(
            """
            SELECT c_attempts, c_last_error, c_next_retry_at, c_claimed_until, c_dead_lettered_at
            FROM t_domain_event_outbox
            WHERE c_id = ?
            """,
            eventId);
    assertThat(row.get("c_attempts")).isEqualTo(1);
    assertThat((String) row.get("c_last_error")).contains("broker down");
    assertThat(row.get("c_claimed_until")).isNull();
    assertThat(row.get("c_dead_lettered_at")).isNull();
    assertThat(((Timestamp) row.get("c_next_retry_at")).toInstant()).isAfter(Instant.now());

    // Should not be claimed while retry backoff is in the future
    assertThat(outboxStore.claim(10, 30)).isEmpty();

    // Advance next_retry_at to the past and retry successfully
    jdbcTemplate.update(
        "UPDATE t_domain_event_outbox SET c_next_retry_at = CURRENT_TIMESTAMP - INTERVAL '1 second'"
            + " WHERE c_id = ?",
        eventId);

    relay.publishPendingEvents();

    Integer remaining =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM t_domain_event_outbox WHERE c_id = ?", Integer.class, eventId);
    assertThat(remaining).isZero();
  }

  @Test
  @SuppressWarnings("unchecked")
  void shouldMoveEventToDeadLetterAfterMaxAttempts() {
    UUID eventId = UUID.randomUUID();
    UUID aggregateId = UUID.randomUUID();
    outbox.enqueue(eventId, "PaymentCancelled", aggregateId, "{\"dlq\":true}", Instant.now());

    KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    CompletableFuture<SendResult<String, String>> failure1 = new CompletableFuture<>();
    failure1.completeExceptionally(new RuntimeException("error-1"));
    CompletableFuture<SendResult<String, String>> failure2 = new CompletableFuture<>();
    failure2.completeExceptionally(new RuntimeException("error-2"));
    given(kafkaTemplate.send(anyString(), anyString(), anyString()))
        .willReturn(failure1)
        .willReturn(failure2);

    DomainEventOutboxRelay relay =
        new DomainEventOutboxRelay(outboxStore, kafkaTemplate, propertiesWithMaxAttempts(2));

    relay.publishPendingEvents();
    jdbcTemplate.update(
        "UPDATE t_domain_event_outbox SET c_next_retry_at = CURRENT_TIMESTAMP - INTERVAL '1 second'"
            + " WHERE c_id = ?",
        eventId);
    relay.publishPendingEvents();

    List<DomainEventOutboxStore.DeadLetteredEvent> deadLettered = outboxStore.loadDeadLettered(10);
    assertThat(deadLettered).hasSize(1);
    assertThat(deadLettered.getFirst().id()).isEqualTo(eventId);
    assertThat(deadLettered.getFirst().attempts()).isEqualTo(2);
    assertThat(deadLettered.getFirst().lastError()).contains("error-2");
    assertThat(outboxStore.claim(10, 30)).isEmpty();
  }

  private static PaymentProperties propertiesWithMaxAttempts(int maxAttempts) {
    PaymentProperties properties = new PaymentProperties();
    properties.getMessaging().setDomainEventsTopic("payment.domain.events");
    properties.getOutbox().setMaxAttempts(maxAttempts);
    properties.getOutbox().setClaimLimit(10);
    properties.getOutbox().setClaimLeaseSeconds(30);
    properties.getOutbox().setSendTimeoutSeconds(5);
    return properties;
  }
}
