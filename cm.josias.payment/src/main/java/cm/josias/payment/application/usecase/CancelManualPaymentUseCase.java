package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.manual.InvalidManualPaymentStateException;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import cm.josias.payment.domain.manual.PaymentRecordCancelledEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

@TransactionalUseCase
public class CancelManualPaymentUseCase {

  private static final String OPERATION = "CANCEL_MANUAL_PAYMENT";

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final RefundRepository refundRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<ManualPaymentView, String> viewSerializer;
  private final Function<String, ManualPaymentView> viewDeserializer;

  public CancelManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      RefundRepository refundRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      Function<ManualPaymentView, String> viewSerializer,
      Function<String, ManualPaymentView> viewDeserializer) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
    this.refundRepository = Objects.requireNonNull(refundRepository, "refundRepository");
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

  public ManualPaymentView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    IdempotencyKey idempotencyKey = IdempotencyKey.of(command.idempotencyKey());
    String requestHash =
        RequestPayloadHasher.sha256Of(
            command.manualPaymentId().toString(), command.cancelledBy(), command.reason());
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> cancel(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<ManualPaymentView> cancel(
      ApplicationId applicationId, Command command) {
    ManualPayment payment =
        manualPaymentRepository.loadForApplication(
            ManualPaymentId.of(command.manualPaymentId()), applicationId);
    if (refundRepository.existsConfirmedForOriginalPayment(
        applicationId, PaymentEntityType.MANUAL_PAYMENT, payment.getId().value())) {
      throw new InvalidManualPaymentStateException(
          "cannot cancel manual payment with confirmed refund");
    }
    ManualPaymentStatus prev = payment.getStatus();
    Instant now = clock.instant();
    PaymentRecordCancelledEvent event =
        payment.cancel(command.cancelledBy(), command.reason(), now);
    manualPaymentRepository.update(payment);

    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            prev.name(),
            ManualPaymentStatus.CANCELLED.name(),
            "CLIENT_API",
            null,
            event.reason(),
            event.cancelledBy(),
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            "MANUAL_PAYMENT_CANCELLED",
            event.cancelledBy(),
            ActorType.CLIENT_APPLICATION,
            prev.name(),
            ManualPaymentStatus.CANCELLED.name(),
            event.reason(),
            null,
            null,
            null,
            now));
    domainEventPublisher.publishPaymentRecordCancelled(event);

    ManualPaymentView view = ManualPaymentMapping.toView(payment);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record Command(
      String idempotencyKey, UUID manualPaymentId, String cancelledBy, String reason) {}
}
