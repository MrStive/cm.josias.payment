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
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundStatus;
import cm.josias.payment.domain.refund.RefundSucceededEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class ConfirmRefundUseCase {

  private static final String OPERATION = "CONFIRM_REFUND";

  private final ClientApplicationContext clientApplicationContext;
  private final RefundRepository refundRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<RefundView, String> viewSerializer;
  private final Function<String, RefundView> viewDeserializer;

  public ConfirmRefundUseCase(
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
            command.refundId().toString(), command.providerRefundId(), command.reason());
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> confirm(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<RefundView> confirm(
      ApplicationId applicationId, Command command) {
    Refund refund =
        refundRepository.loadForApplication(RefundId.of(command.refundId()), applicationId);
    RefundStatus prev = refund.getStatus();
    Instant now = clock.instant();
    RefundSucceededEvent event = refund.markSucceeded(command.providerRefundId(), now);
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
            RefundStatus.SUCCEEDED.name(),
            "CLIENT_API",
            refund.getProviderRefundId(),
            command.reason() == null ? "refund confirmed" : command.reason(),
            actor,
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.REFUND,
            refund.getId().value().toString(),
            "REFUND_SUCCEEDED",
            actor,
            ActorType.CLIENT_APPLICATION,
            prev.name(),
            RefundStatus.SUCCEEDED.name(),
            command.reason(),
            refund.getProviderRefundId(),
            null,
            null,
            now));
    domainEventPublisher.publishRefundSucceeded(event);

    RefundView view = RefundMapping.toView(refund);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record Command(
      String idempotencyKey,
      UUID refundId,
      @Nullable String providerRefundId,
      @Nullable String reason) {}
}
