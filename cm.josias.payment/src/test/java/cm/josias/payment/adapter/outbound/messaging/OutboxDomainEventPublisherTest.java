package cm.josias.payment.adapter.outbound.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import cm.josias.payment.application.outbound.DomainEventOutbox;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import cm.josias.payment.domain.manual.PaymentRecordCancelledEvent;
import cm.josias.payment.domain.manual.PaymentRecordCorrectedEvent;
import cm.josias.payment.domain.manual.PaymentRecordedEvent;
import cm.josias.payment.domain.manual.PaymentRejectedEvent;
import cm.josias.payment.domain.manual.PaymentValidatedEvent;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.refund.RefundExecutionMode;
import cm.josias.payment.domain.refund.RefundFailedEvent;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundSucceededEvent;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class OutboxDomainEventPublisherTest {

  private final DomainEventOutbox outbox = mock(DomainEventOutbox.class);
  private final ObjectMapper objectMapper = new ObjectMapper();
  private final OutboxDomainEventPublisher publisher =
      new OutboxDomainEventPublisher(outbox, objectMapper);

  @Test
  void shouldSerializePaymentCancelledEnvelope() {
    UUID requestId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T10:15:30Z");
    publisher.publishPaymentCancelled(
        new PaymentCancelledEvent(
            PaymentRequestId.of(requestId),
            null,
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-1",
            "USER-1",
            Money.positive(new BigDecimal("10000"), CurrencyCode.of("XAF")),
            "caller cancelled",
            now));

    ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentCancelled"),
            eq(requestId),
            payloadCaptor.capture(),
            eq(now));

    JsonNode envelope = objectMapper.readTree(payloadCaptor.getValue());
    assertThat(envelope.get("eventType").asString()).isEqualTo("PaymentCancelled");
    assertThat(envelope.get("aggregateId").asString()).isEqualTo(requestId.toString());
    assertThat(envelope.get("payload").get("externalReference").asString()).isEqualTo("EXT-1");
    assertThat(envelope.get("payload").get("currency").asString()).isEqualTo("XAF");
  }

  @Test
  void shouldSerializePaymentExpiredEnvelope() {
    UUID requestId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T12:00:00Z");
    publisher.publishPaymentExpired(
        new PaymentExpiredEvent(
            PaymentRequestId.of(requestId),
            null,
            ApplicationId.of("APP-BETA"),
            null,
            "EXT-2",
            "USER-2",
            Money.positive(new BigDecimal("2500"), CurrencyCode.of("XAF")),
            "validity window elapsed",
            now));

    ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentExpired"),
            eq(requestId),
            payloadCaptor.capture(),
            eq(now));

    JsonNode envelope = objectMapper.readTree(payloadCaptor.getValue());
    assertThat(envelope.get("eventType").asString()).isEqualTo("PaymentExpired");
    assertThat(envelope.get("aggregateId").asString()).isEqualTo(requestId.toString());
    assertThat(envelope.get("payload").get("reason").asString())
        .isEqualTo("validity window elapsed");
  }

  @Test
  void shouldSerializePaymentSucceededAndPaymentFailedEnvelopes() {
    UUID requestId = UUID.randomUUID();
    UUID txId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T13:00:00Z");

    publisher.publishPaymentSucceeded(
        new PaymentSucceededEvent(
            PaymentRequestId.of(requestId),
            PaymentTransactionId.of(txId),
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-S",
            "USER-1",
            Money.positive(new BigDecimal("10000"), CurrencyCode.of("XAF")),
            PaymentMethod.ORANGE_MONEY,
            ProviderCode.of("FLUTTERWAVE"),
            "FLW-REF-1",
            new BigDecimal("150"),
            now));

    publisher.publishPaymentFailed(
        new PaymentFailedEvent(
            PaymentRequestId.of(requestId),
            PaymentTransactionId.of(txId),
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-F",
            "USER-1",
            Money.positive(new BigDecimal("10000"), CurrencyCode.of("XAF")),
            PaymentMethod.CARD,
            ProviderCode.of("FLUTTERWAVE"),
            "FLW-REF-2",
            "DECLINED",
            "card declined",
            now));

    ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentSucceeded"),
            eq(txId),
            payloadCaptor.capture(),
            eq(now));
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentFailed"),
            eq(txId),
            payloadCaptor.capture(),
            eq(now));

    assertThat(payloadCaptor.getAllValues()).hasSize(2);
    JsonNode succeeded = objectMapper.readTree(payloadCaptor.getAllValues().get(0));
    assertThat(succeeded.get("eventType").asString()).isEqualTo("PaymentSucceeded");
    assertThat(succeeded.get("payload").get("provider").asString()).isEqualTo("FLUTTERWAVE");
    JsonNode failed = objectMapper.readTree(payloadCaptor.getAllValues().get(1));
    assertThat(failed.get("eventType").asString()).isEqualTo("PaymentFailed");
    assertThat(failed.get("payload").get("failureCode").asString()).isEqualTo("DECLINED");
  }

  @Test
  void shouldSerializeManualPaymentDomainEvents() {
    UUID mpId = UUID.randomUUID();
    UUID corrId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T14:00:00Z");
    Money amount = Money.positive(new BigDecimal("100000"), CurrencyCode.of("XAF"));

    publisher.publishPaymentRecorded(
        new PaymentRecordedEvent(
            ManualPaymentId.of(mpId),
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-M",
            "OM-123",
            "USER-1",
            amount,
            PaymentMethod.ORANGE_MONEY,
            "ADMIN-1",
            ManualPaymentStatus.PENDING_VALIDATION,
            false,
            now,
            now));
    publisher.publishPaymentValidated(
        new PaymentValidatedEvent(
            ManualPaymentId.of(mpId),
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-M",
            "USER-1",
            amount,
            "CHECKER-1",
            "ok",
            now));
    publisher.publishPaymentRejected(
        new PaymentRejectedEvent(
            ManualPaymentId.of(mpId),
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-M",
            "USER-1",
            amount,
            "CHECKER-1",
            "bad proof",
            now));
    publisher.publishPaymentRecordCorrected(
        new PaymentRecordCorrectedEvent(
            ManualPaymentId.of(mpId),
            corrId,
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-M",
            "ADMIN-2",
            "typo",
            "{\"amount\":100000}",
            "{\"amount\":95000}",
            now));
    publisher.publishPaymentRecordCancelled(
        new PaymentRecordCancelledEvent(
            ManualPaymentId.of(mpId),
            ApplicationId.of("APP-ALPHA"),
            "SRC-A",
            "EXT-M",
            "USER-1",
            amount,
            "ADMIN-3",
            "error",
            now));

    ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentRecorded"),
            eq(mpId),
            payloadCaptor.capture(),
            eq(now));
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentValidated"),
            eq(mpId),
            payloadCaptor.capture(),
            eq(now));
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentRejected"),
            eq(mpId),
            payloadCaptor.capture(),
            eq(now));
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentRecordCorrected"),
            eq(mpId),
            payloadCaptor.capture(),
            eq(now));
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("PaymentRecordCancelled"),
            eq(mpId),
            payloadCaptor.capture(),
            eq(now));

    assertThat(payloadCaptor.getAllValues()).hasSize(5);
  }

  @Test
  void shouldSerializeRefundDomainEvents() {
    UUID refundId = UUID.randomUUID();
    UUID originalId = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T15:00:00Z");
    Money amount = Money.positive(new BigDecimal("30000"), CurrencyCode.of("XAF"));

    publisher.publishRefundSucceeded(
        new RefundSucceededEvent(
            RefundId.of(refundId),
            PaymentEntityType.PAYMENT_TRANSACTION,
            originalId,
            ApplicationId.of("APP-ALPHA"),
            RefundExecutionMode.ELECTRONIC,
            PaymentMethod.ORANGE_MONEY,
            ProviderCode.of("FLUTTERWAVE"),
            "FLW-RFD-1",
            amount,
            "partial",
            "ADMIN-1",
            now));
    publisher.publishRefundFailed(
        new RefundFailedEvent(
            RefundId.of(refundId),
            PaymentEntityType.PAYMENT_TRANSACTION,
            originalId,
            ApplicationId.of("APP-ALPHA"),
            RefundExecutionMode.ELECTRONIC,
            PaymentMethod.ORANGE_MONEY,
            ProviderCode.of("FLUTTERWAVE"),
            "FLW-RFD-1",
            amount,
            "partial",
            "ADMIN-1",
            "DECLINED",
            "provider declined",
            now));

    ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("RefundSucceeded"),
            eq(refundId),
            payloadCaptor.capture(),
            eq(now));
    verify(outbox)
        .enqueue(
            ArgumentCaptor.forClass(UUID.class).capture(),
            eq("RefundFailed"),
            eq(refundId),
            payloadCaptor.capture(),
            eq(now));
    assertThat(payloadCaptor.getAllValues()).hasSize(2);
  }
}
