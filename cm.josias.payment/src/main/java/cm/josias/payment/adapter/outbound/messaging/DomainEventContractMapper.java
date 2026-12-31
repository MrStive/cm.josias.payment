package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.generated.payment.adapter.outbound.messaging.PaymentCancelledEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentExpiredEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentFailedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentRecordCancelledEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentRecordCorrectedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentRecordedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentRejectedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentSucceededEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.PaymentValidatedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.RefundFailedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.RefundSucceededEventDTO;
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
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Maps domain events to the stable outbound DTOs generated from the event contract. */
public class DomainEventContractMapper {

  public Object toContractPayload(String type, Object event) {
    if (event instanceof PaymentSucceededEvent e) {
      return new PaymentSucceededEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .paymentMethod(e.paymentMethod().name())
          .provider(e.providerCode().value())
          .providerReference(e.providerReference())
          .providerFeeAmount(e.providerFeeAmount())
          .confirmedAt(toUtcLocalDateTime(e.confirmedAt()));
    }
    if (event instanceof PaymentFailedEvent e) {
      return new PaymentFailedEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .paymentMethod(e.paymentMethod().name())
          .provider(e.providerCode().value())
          .providerReference(e.providerReference())
          .failureCode(e.failureCode())
          .failureReason(e.failureReason())
          .failedAt(toUtcLocalDateTime(e.failedAt()));
    }
    if (event instanceof PaymentCancelledEvent e) {
      return new PaymentCancelledEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .reason(e.reason())
          .cancelledAt(toUtcLocalDateTime(e.cancelledAt()));
    }
    if (event instanceof PaymentExpiredEvent e) {
      return new PaymentExpiredEventDTO()
          .paymentRequestId(e.paymentRequestId().value())
          .transactionId(e.transactionId())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .reason(e.reason())
          .expiredAt(toUtcLocalDateTime(e.expiredAt()));
    }
    if (event instanceof PaymentRecordedEvent e) {
      return new PaymentRecordedEventDTO()
          .manualPaymentId(e.manualPaymentId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .externalTransferReference(e.externalTransferReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .paymentMethod(e.paymentMethod().name())
          .recordedBy(e.recordedBy())
          .status(e.status().name())
          .potentialDuplicate(e.potentialDuplicate())
          .receivedAt(toUtcLocalDateTime(e.receivedAt()))
          .recordedAt(toUtcLocalDateTime(e.recordedAt()));
    }
    if (event instanceof PaymentValidatedEvent e) {
      return new PaymentValidatedEventDTO()
          .manualPaymentId(e.manualPaymentId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .validatedBy(e.validatedBy())
          .reason(e.reason())
          .validatedAt(toUtcLocalDateTime(e.validatedAt()));
    }
    if (event instanceof PaymentRejectedEvent e) {
      return new PaymentRejectedEventDTO()
          .manualPaymentId(e.manualPaymentId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .rejectedBy(e.rejectedBy())
          .reason(e.reason())
          .rejectedAt(toUtcLocalDateTime(e.rejectedAt()));
    }
    if (event instanceof PaymentRecordCorrectedEvent e) {
      return new PaymentRecordCorrectedEventDTO()
          .manualPaymentId(e.manualPaymentId().value())
          .correctionId(e.correctionId())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .correctedBy(e.correctedBy())
          .reason(e.reason())
          .previousValues(e.previousValues())
          .newValues(e.newValues())
          .correctedAt(toUtcLocalDateTime(e.correctedAt()));
    }
    if (event instanceof PaymentRecordCancelledEvent e) {
      return new PaymentRecordCancelledEventDTO()
          .manualPaymentId(e.manualPaymentId().value())
          .applicationId(e.applicationId().value())
          .sourceSystem(e.sourceSystem())
          .externalReference(e.externalReference())
          .payerReference(e.payerReference())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .cancelledBy(e.cancelledBy())
          .reason(e.reason())
          .cancelledAt(toUtcLocalDateTime(e.cancelledAt()));
    }
    if (event instanceof RefundSucceededEvent e) {
      return new RefundSucceededEventDTO()
          .refundId(e.refundId().value())
          .originalPaymentType(e.originalPaymentType().name())
          .originalPaymentId(e.originalPaymentId())
          .applicationId(e.applicationId().value())
          .executionMode(e.executionMode().name())
          .refundMethod(e.refundMethod().name())
          .providerCode(e.providerCode() == null ? null : e.providerCode().value())
          .providerRefundId(e.providerRefundId())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .reason(e.reason())
          .requestedBy(e.requestedBy())
          .confirmedAt(toUtcLocalDateTime(e.confirmedAt()));
    }
    if (event instanceof RefundFailedEvent e) {
      return new RefundFailedEventDTO()
          .refundId(e.refundId().value())
          .originalPaymentType(e.originalPaymentType().name())
          .originalPaymentId(e.originalPaymentId())
          .applicationId(e.applicationId().value())
          .executionMode(e.executionMode().name())
          .refundMethod(e.refundMethod().name())
          .providerCode(e.providerCode() == null ? null : e.providerCode().value())
          .providerRefundId(e.providerRefundId())
          .amount(e.amount().amount())
          .currency(e.amount().currency().value())
          .reason(e.reason())
          .requestedBy(e.requestedBy())
          .failureCode(e.failureCode())
          .failureReason(e.failureReason())
          .failedAt(toUtcLocalDateTime(e.failedAt()));
    }
    throw new IllegalArgumentException("Unsupported domain event type: " + type);
  }

  private static LocalDateTime toUtcLocalDateTime(Instant instant) {
    return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
  }
}
