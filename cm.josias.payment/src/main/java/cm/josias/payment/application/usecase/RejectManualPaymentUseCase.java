package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import cm.josias.payment.domain.manual.PaymentRejectedEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;

@TransactionalUseCase
public class RejectManualPaymentUseCase {

  private static final String OPERATION = "REJECT_MANUAL_PAYMENT";

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<ManualPaymentView, String> viewSerializer;
  private final Function<String, ManualPaymentView> viewDeserializer;

  public RejectManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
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
            command.manualPaymentId().toString(), command.rejectedBy(), command.reason());
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> reject(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<ManualPaymentView> reject(
      ApplicationId applicationId, Command command) {
    ManualPayment payment =
        manualPaymentRepository.loadForApplication(
            ManualPaymentId.of(command.manualPaymentId()), applicationId);
    ManualPaymentStatus prev = payment.getStatus();
    Instant now = clock.instant();
    PaymentRejectedEvent event = payment.reject(command.rejectedBy(), command.reason(), now);
    manualPaymentRepository.update(payment);

    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            prev.name(),
            ManualPaymentStatus.REJECTED.name(),
            "CLIENT_API",
            null,
            event.reason(),
            event.rejectedBy(),
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            "MANUAL_PAYMENT_REJECTED",
            event.rejectedBy(),
            ActorType.CLIENT_APPLICATION,
            prev.name(),
            ManualPaymentStatus.REJECTED.name(),
            event.reason(),
            null,
            null,
            null,
            now));
    domainEventPublisher.publishPaymentRejected(event);

    ManualPaymentView view = ManualPaymentMapping.toView(payment);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record Command(
      String idempotencyKey, UUID manualPaymentId, String rejectedBy, String reason) {}
}
