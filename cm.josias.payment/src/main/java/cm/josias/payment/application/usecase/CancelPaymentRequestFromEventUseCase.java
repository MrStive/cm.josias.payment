package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class CancelPaymentRequestFromEventUseCase {

  private final PaymentRequestRepository paymentRequestRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final Clock clock;

  public CancelPaymentRequestFromEventUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      Clock clock) {
    this.paymentRequestRepository =
        Objects.requireNonNull(paymentRequestRepository, "paymentRequestRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public void execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = ApplicationId.of(command.applicationId());
    PaymentRequest request =
        paymentRequestRepository.loadForApplication(
            PaymentRequestId.of(command.paymentRequestId()), applicationId);
    if (request.getStatus() == PaymentRequestStatus.CANCELLED) {
      return;
    }

    Instant now = clock.instant();
    PaymentCancelledEvent event = request.cancel(command.reason(), now);
    paymentRequestRepository.update(request);

    String actor =
        (command.requestedBy() != null && !command.requestedBy().isBlank())
            ? command.requestedBy()
            : applicationId.value();

    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.PAYMENT_REQUEST,
            request.getId().value().toString(),
            PaymentRequestStatus.OPEN.name(),
            PaymentRequestStatus.CANCELLED.name(),
            "INBOUND_EVENT",
            command.inboundEventId(),
            event.reason(),
            actor,
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.PAYMENT_REQUEST,
            request.getId().value().toString(),
            "PAYMENT_REQUEST_CANCELLED",
            actor,
            ActorType.CLIENT_APPLICATION,
            PaymentRequestStatus.OPEN.name(),
            PaymentRequestStatus.CANCELLED.name(),
            event.reason(),
            null,
            command.inboundEventId(),
            null,
            now));
    domainEventPublisher.publishPaymentCancelled(event);
  }

  public record Command(
      String inboundEventId,
      String applicationId,
      UUID paymentRequestId,
      @Nullable String requestedBy,
      String reason) {}
}
