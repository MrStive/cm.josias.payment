package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.payment.config.PaymentProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Polls and publishes claimed outbox entries using at-least-once delivery. */
@Slf4j
@Component
@ConditionalOnProperty(name = "payment.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class DomainEventOutboxRelay {

  private final DomainEventOutboxStore outboxStore;
  private final KafkaTemplate<String, String> kafkaTemplate;
  private final String topic;
  private final int maxAttempts;
  private final int claimLimit;
  private final int claimLeaseSeconds;
  private final int sendTimeoutSeconds;

  public DomainEventOutboxRelay(
      DomainEventOutboxStore outboxStore,
      KafkaTemplate<String, String> kafkaTemplate,
      PaymentProperties properties) {
    this.outboxStore = outboxStore;
    this.kafkaTemplate = kafkaTemplate;
    this.topic = properties.getMessaging().getDomainEventsTopic();
    this.maxAttempts = properties.getOutbox().getMaxAttempts();
    this.claimLimit = properties.getOutbox().getClaimLimit();
    this.claimLeaseSeconds = properties.getOutbox().getClaimLeaseSeconds();
    this.sendTimeoutSeconds = properties.getOutbox().getSendTimeoutSeconds();
  }

  @Scheduled(fixedDelayString = "${payment.outbox.poll-delay-ms:1000}")
  public void publishPendingEvents() {
    for (var event : outboxStore.claim(claimLimit, claimLeaseSeconds)) {
      try {
        kafkaTemplate
            .send(topic, partitionKey(event), event.payload())
            .get(sendTimeoutSeconds, TimeUnit.SECONDS);
        outboxStore.markPublished(event.id());
      } catch (Exception exception) {
        Throwable failure =
            exception instanceof java.util.concurrent.ExecutionException
                    && exception.getCause() != null
                ? exception.getCause()
                : exception;
        int attempt = event.attempts() + 1;
        Instant retryAt = Instant.now().plus(retryDelay(attempt));
        outboxStore.markFailed(event.id(), failure.getMessage(), maxAttempts, retryAt);
        if (attempt >= maxAttempts) {
          log.error(
              "Domain event {} ({}) moved to outbox dead-letter state after {} attempts",
              event.id(),
              event.type(),
              attempt,
              failure);
        } else {
          log.warn(
              "Domain event {} ({}) publication failed; retry {} scheduled at {}",
              event.id(),
              event.type(),
              attempt,
              retryAt,
              failure);
        }
      }
    }
  }

  private static String partitionKey(DomainEventOutboxStore.PendingEvent event) {
    return event.aggregateId() == null ? event.id().toString() : event.aggregateId().toString();
  }

  private Duration retryDelay(int attempt) {
    long seconds = Math.min(3600, 5L << Math.min(10, Math.max(0, attempt - 1)));
    return Duration.ofSeconds(seconds);
  }
}
