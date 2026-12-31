package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundFailedEvent;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class FailRefundUseCase {

  private static final String OPERATION = "FAIL_REFUND";

  private final ClientApplicationContext clientApplicationContext;
  private final RefundRepository refundRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<RefundView, String> viewSerializer;
  private final Function<String, RefundView> viewDeserializer;

  public FailRefundUseCase(
      ClientApplicationContext clientApplicationContext,
      RefundRepository refundRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      Function<RefundView, String> viewSerializer,
      Function<String, RefundView> viewDeserializer) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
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

  public RefundView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    IdempotencyKey idempotencyKey = IdempotencyKey.of(command.idempotencyKey());
    String requestHash =
        RequestPayloadHasher.sha256Of(
            command.refundId().toString(),
            command.providerRefundId(),
            command.failureCode(),
            command.failureReason());
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> fail(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<RefundView> fail(
      ApplicationId applicationId, Command command) {
    Refund refund =
        refundRepository.loadForApplication(RefundId.of(command.refundId()), applicationId);
    RefundStatus prev = refund.getStatus();
    Instant now = clock.instant();
    RefundFailedEvent event =
        refund.markFailed(
            command.providerRefundId(), command.failureCode(), command.failureReason(), now);
    refundRepository.update(refund);

    String actor =
        clientApplicationContext.currentAuthenticatedSubject().orElse(applicationId.value());
    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.REFUND,
            refund.getId().value().toString(),
            prev.name(),
            RefundStatus.FAILED.name(),
            "CLIENT_API",
            refund.getProviderRefundId(),
            command.failureReason(),
            actor,
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.REFUND,
            refund.getId().value().toString(),
            "REFUND_FAILED",
            actor,
            ActorType.CLIENT_APPLICATION,
            prev.name(),
            RefundStatus.FAILED.name(),
            command.failureReason(),
            refund.getProviderRefundId(),
            null,
            command.failureCode() == null ? null : "code=" + command.failureCode(),
            now));
    domainEventPublisher.publishRefundFailed(event);

    RefundView view = RefundMapping.toView(refund);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record Command(
      String idempotencyKey,
      UUID refundId,
      @Nullable String providerRefundId,
      @Nullable String failureCode,
      String failureReason) {}
}
