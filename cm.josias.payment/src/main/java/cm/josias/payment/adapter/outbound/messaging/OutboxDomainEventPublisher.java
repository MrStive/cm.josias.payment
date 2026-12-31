package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.generated.payment.adapter.outbound.messaging.DomainEventType;
import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.domain.manual.PaymentRecordCancelledEvent;
import cm.josias.payment.domain.manual.PaymentRecordCorrectedEvent;
import cm.josias.payment.domain.manual.PaymentRecordedEvent;
import cm.josias.payment.domain.manual.PaymentRejectedEvent;
import cm.josias.payment.domain.manual.PaymentValidatedEvent;
import cm.josias.payment.domain.refund.RefundFailedEvent;
import cm.josias.payment.domain.refund.RefundSucceededEvent;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;
import java.time.Instant;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
public class OutboxDomainEventPublisher implements DomainEventPublisher {

  private final DomainEventOutbox outbox;
  private final ObjectMapper objectMapper;
  private final DomainEventContractMapper contractMapper;

  public OutboxDomainEventPublisher(DomainEventOutbox outbox, ObjectMapper objectMapper) {
    this.outbox = outbox;
    this.objectMapper = objectMapper;
    this.contractMapper = new DomainEventContractMapper();
  }

  private void enqueue(UUID aggregateId, String type, Object event, Instant occurredAt) {
    try {
      UUID eventId = UUID.randomUUID();
      var envelope =
          new EventEnvelope(
              eventId,
              DomainEventType.fromValue(type),
              aggregateId,
              occurredAt.toString(),
              contractMapper.toContractPayload(type, event));
      var serializedPayload = objectMapper.writeValueAsString(envelope);
      outbox.enqueue(eventId, type, aggregateId, serializedPayload, occurredAt);
    } catch (JacksonException exception) {
      throw new IllegalStateException("Unable to serialize domain event " + type, exception);
    }
  }

  public record EventEnvelope(
      UUID eventId,
      DomainEventType eventType,
      UUID aggregateId,
      String occurredAt,
      Object payload) {}

  @Override
  public void publishPaymentSucceeded(PaymentSucceededEvent event) {
    enqueue(event.transactionId().value(), "PaymentSucceeded", event, event.confirmedAt());
    log.info("PaymentSucceeded event queued for transaction {}", event.transactionId().value());
  }

  @Override
  public void publishPaymentFailed(PaymentFailedEvent event) {
    enqueue(event.transactionId().value(), "PaymentFailed", event, event.failedAt());
    log.info("PaymentFailed event queued for transaction {}", event.transactionId().value());
  }

  @Override
  public void publishPaymentCancelled(PaymentCancelledEvent event) {
    UUID aggregateId =
        event.transactionId() != null ? event.transactionId() : event.paymentRequestId().value();
    enqueue(aggregateId, "PaymentCancelled", event, event.cancelledAt());
    log.info("PaymentCancelled event queued for aggregate {}", aggregateId);
  }

  @Override
  public void publishPaymentExpired(PaymentExpiredEvent event) {
    UUID aggregateId =
        event.transactionId() != null ? event.transactionId() : event.paymentRequestId().value();
    enqueue(aggregateId, "PaymentExpired", event, event.expiredAt());
    log.info("PaymentExpired event queued for aggregate {}", aggregateId);
  }

  @Override
  public void publishPaymentRecorded(PaymentRecordedEvent event) {
    enqueue(event.manualPaymentId().value(), "PaymentRecorded", event, event.recordedAt());
    log.info("PaymentRecorded event queued for manual payment {}", event.manualPaymentId().value());
  }

  @Override
  public void publishPaymentValidated(PaymentValidatedEvent event) {
    enqueue(event.manualPaymentId().value(), "PaymentValidated", event, event.validatedAt());
    log.info(
        "PaymentValidated event queued for manual payment {}", event.manualPaymentId().value());
  }

  @Override
  public void publishPaymentRejected(PaymentRejectedEvent event) {
    enqueue(event.manualPaymentId().value(), "PaymentRejected", event, event.rejectedAt());
    log.info("PaymentRejected event queued for manual payment {}", event.manualPaymentId().value());
  }

  @Override
  public void publishPaymentRecordCorrected(PaymentRecordCorrectedEvent event) {
    enqueue(event.manualPaymentId().value(), "PaymentRecordCorrected", event, event.correctedAt());
    log.info(
        "PaymentRecordCorrected event queued for manual payment {}",
        event.manualPaymentId().value());
  }

  @Override
  public void publishPaymentRecordCancelled(PaymentRecordCancelledEvent event) {
    enqueue(event.manualPaymentId().value(), "PaymentRecordCancelled", event, event.cancelledAt());
    log.info(
        "PaymentRecordCancelled event queued for manual payment {}",
        event.manualPaymentId().value());
  }

  @Override
  public void publishRefundSucceeded(RefundSucceededEvent event) {
    enqueue(event.refundId().value(), "RefundSucceeded", event, event.confirmedAt());
    log.info("RefundSucceeded event queued for refund {}", event.refundId().value());
  }

  @Override
  public void publishRefundFailed(RefundFailedEvent event) {
    enqueue(event.refundId().value(), "RefundFailed", event, event.failedAt());
    log.info("RefundFailed event queued for refund {}", event.refundId().value());
  }
}
