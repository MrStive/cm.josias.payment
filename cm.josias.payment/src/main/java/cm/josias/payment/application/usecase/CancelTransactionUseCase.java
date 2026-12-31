package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class CancelTransactionUseCase {

  private static final String OPERATION = "CANCEL_TRANSACTION";

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentRequestRepository requestRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<PaymentTransactionView, String> viewSerializer;
  private final Function<String, PaymentTransactionView> viewDeserializer;

  public CancelTransactionUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      Function<PaymentTransactionView, String> viewSerializer,
      Function<String, PaymentTransactionView> viewDeserializer) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.requestRepository = Objects.requireNonNull(requestRepository, "requestRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.idempotentExecutor = Objects.requireNonNull(idempotentExecutor, "idempotentExecutor");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.viewSerializer = Objects.requireNonNull(viewSerializer, "viewSerializer");
    this.viewDeserializer = Objects.requireNonNull(viewDeserializer, "viewDeserializer");
  }

  public PaymentTransactionView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    IdempotencyKey idempotencyKey = IdempotencyKey.of(command.idempotencyKey());
    String requestHash =
        RequestPayloadHasher.sha256Of(
            command.transactionId().toString(), command.reason(), command.requestedBy());
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> cancel(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<PaymentTransactionView> cancel(
      ApplicationId applicationId, Command command) {
    PaymentTransaction tx =
        transactionRepository.loadForApplication(
            PaymentTransactionId.of(command.transactionId()), applicationId);
    PaymentRequest request =
        requestRepository.loadForApplication(tx.getPaymentRequestId(), applicationId);
    Instant now = clock.instant();
    PaymentCancelledEvent event =
        tx.cancel(
            command.reason(),
            request.getExternalReference().value(),
            request.getPayerReference().value(),
            request.getSourceSystem() == null ? null : request.getSourceSystem().value(),
            now);
    transactionRepository.update(tx);

    String actor =
        (command.requestedBy() != null && !command.requestedBy().isBlank())
            ? command.requestedBy()
            : clientApplicationContext.currentAuthenticatedSubject().orElse(applicationId.value());

    PaymentRequestStatus prevReq = request.getStatus();
    if (prevReq == PaymentRequestStatus.PROCESSING) {
      request.reopenAfterFailedAttempt(now);
      requestRepository.update(request);
      statusHistoryRepository.append(
          new PaymentStatusChange(
              UUID.randomUUID(),
              applicationId,
              PaymentEntityType.PAYMENT_REQUEST,
              request.getId().value().toString(),
              prevReq.name(),
              request.getStatus().name(),
              "TRANSACTION_CANCELLED",
              null,
              event.reason(),
              actor,
              now));
    }

    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.PAYMENT_TRANSACTION,
            tx.getId().value().toString(),
            TransactionStatus.PENDING.name(),
            TransactionStatus.CANCELLED.name(),
            "CLIENT_API",
            null,
            event.reason(),
            actor,
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.PAYMENT_TRANSACTION,
            tx.getId().value().toString(),
            "TRANSACTION_CANCELLED",
            actor,
            ActorType.CLIENT_APPLICATION,
            TransactionStatus.PENDING.name(),
            TransactionStatus.CANCELLED.name(),
            event.reason(),
            tx.getProviderReference(),
            null,
            null,
            now));
    domainEventPublisher.publishPaymentCancelled(event);

    PaymentTransactionView view = PaymentTransactionMapping.toView(tx);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record Command(
      String idempotencyKey, UUID transactionId, String reason, @Nullable String requestedBy) {}
}
