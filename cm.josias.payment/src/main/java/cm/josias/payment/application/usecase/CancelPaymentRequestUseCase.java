package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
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
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class CancelPaymentRequestUseCase {

  private static final String OPERATION = "CANCEL_PAYMENT_REQUEST";

  private final PaymentRequestRepository paymentRequestRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final ClientApplicationContext clientApplicationContext;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<PaymentRequestView, String> viewSerializer;
  private final Function<String, PaymentRequestView> viewDeserializer;

  public CancelPaymentRequestUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      ClientApplicationContext clientApplicationContext,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      Function<PaymentRequestView, String> viewSerializer,
      Function<String, PaymentRequestView> viewDeserializer) {
    this.paymentRequestRepository =
        Objects.requireNonNull(paymentRequestRepository, "paymentRequestRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.idempotentExecutor = Objects.requireNonNull(idempotentExecutor, "idempotentExecutor");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.viewSerializer = Objects.requireNonNull(viewSerializer, "viewSerializer");
    this.viewDeserializer = Objects.requireNonNull(viewDeserializer, "viewDeserializer");
  }

  public PaymentRequestView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    IdempotencyKey idempotencyKey = IdempotencyKey.of(command.idempotencyKey());
    String requestHash =
        RequestPayloadHasher.sha256Of(
            command.requestId().toString(), command.reason(), command.requestedBy());

    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> cancel(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<PaymentRequestView> cancel(
      ApplicationId applicationId, Command command) {
    PaymentRequest request =
        paymentRequestRepository.loadForApplication(
            PaymentRequestId.of(command.requestId()), applicationId);
    Instant now = clock.instant();
    PaymentCancelledEvent event = request.cancel(command.reason(), now);
    paymentRequestRepository.update(request);

    String actor =
        (command.requestedBy() != null && !command.requestedBy().isBlank())
            ? command.requestedBy()
            : clientApplicationContext.currentAuthenticatedSubject().orElse(applicationId.value());

    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.PAYMENT_REQUEST,
            request.getId().value().toString(),
            PaymentRequestStatus.OPEN.name(),
            PaymentRequestStatus.CANCELLED.name(),
            "CLIENT_API",
            null,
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
            null,
            null,
            now));
    domainEventPublisher.publishPaymentCancelled(event);

    PaymentRequestView view = PaymentRequestMapping.toView(request);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record Command(
      String idempotencyKey, UUID requestId, String reason, @Nullable String requestedBy) {}
}
