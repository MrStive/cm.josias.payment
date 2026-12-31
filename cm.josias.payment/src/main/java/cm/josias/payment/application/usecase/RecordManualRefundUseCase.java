package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import cm.josias.payment.domain.manual.PaymentEvidence;
import cm.josias.payment.domain.refund.InvalidRefundStateException;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class RecordManualRefundUseCase {

  private static final String OPERATION = "RECORD_MANUAL_REFUND";

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;
  private final ManualPaymentRepository manualPaymentRepository;
  private final RefundRepository refundRepository;
  private final PaymentEvidenceRepository evidenceRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final ReferenceGenerator referenceGenerator;
  private final boolean manualEvidenceRequired;
  private final Clock clock;
  private final Function<RefundView, String> viewSerializer;
  private final Function<String, RefundView> viewDeserializer;

  public RecordManualRefundUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      ManualPaymentRepository manualPaymentRepository,
      RefundRepository refundRepository,
      PaymentEvidenceRepository evidenceRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotentOperationExecutor idempotentExecutor,
      ReferenceGenerator referenceGenerator,
      boolean manualEvidenceRequired,
      Clock clock,
      Function<RefundView, String> viewSerializer,
      Function<String, RefundView> viewDeserializer) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
    this.refundRepository = Objects.requireNonNull(refundRepository, "refundRepository");
    this.evidenceRepository = Objects.requireNonNull(evidenceRepository, "evidenceRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.idempotentExecutor = Objects.requireNonNull(idempotentExecutor, "idempotentExecutor");
    this.referenceGenerator = Objects.requireNonNull(referenceGenerator, "referenceGenerator");
    this.manualEvidenceRequired = manualEvidenceRequired;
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
            command.originalPaymentType(),
            command.originalPaymentId().toString(),
            command.amount() == null ? null : command.amount().toPlainString(),
            command.currency(),
            command.refundMethod(),
            command.reason(),
            command.requestedBy(),
            String.valueOf(Boolean.TRUE.equals(command.confirmed())));
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> record(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<RefundView> record(
      ApplicationId applicationId, Command command) {
    if (manualEvidenceRequired && command.evidence() == null) {
      throw new InvalidDomainValueException(
          "evidence is required for manual refunds by configuration");
    }

    PaymentEntityType originalType =
        RefundMapping.parseOriginalPaymentType(command.originalPaymentType());
    CurrencyCode currency = CurrencyCode.of(command.currency());
    PaymentMethod method = RefundMapping.parseMethod(command.refundMethod());
    Money originalAmount = resolveAndValidateOriginalPayment(applicationId, originalType, command);
    if (!currency.equals(originalAmount.currency())) {
      throw new InvalidDomainValueException("refund currency must match original payment currency");
    }

    BigDecimal alreadyRefundedOrReserved =
        refundRepository.sumReservedOrConfirmedAmount(
            applicationId, originalType, command.originalPaymentId());
    BigDecimal remainingRaw =
        originalAmount.amount().subtract(alreadyRefundedOrReserved).max(BigDecimal.ZERO);
    Money remaining = Money.nonNegative(remainingRaw, currency);

    Instant now = clock.instant();
    String internalRef = "RFD-" + referenceGenerator.generateTransactionReference();
    var outcome =
        Refund.recordManualExternal(
            RefundId.of(UUID.randomUUID()),
            applicationId,
            originalType,
            command.originalPaymentId(),
            internalRef,
            method,
            Money.positive(command.amount(), currency),
            remaining,
            command.reason(),
            command.requestedBy(),
            Boolean.TRUE.equals(command.confirmed()),
            now);
    Refund refund = outcome.refund();
    refundRepository.insert(refund);

    if (command.evidence() != null) {
      EvidenceInput ev = command.evidence();
      evidenceRepository.append(
          new PaymentEvidence(
              UUID.randomUUID(),
              applicationId,
              PaymentEntityType.REFUND,
              refund.getId().value().toString(),
              ev.fileReference(),
              ev.fileType(),
              ev.uploadedBy(),
              now));
    }

    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.REFUND,
            refund.getId().value().toString(),
            null,
            refund.getStatus().name(),
            "CLIENT_API",
            null,
            refund.getReason().value(),
            refund.getRequestedBy().value(),
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.REFUND,
            refund.getId().value().toString(),
            "MANUAL_REFUND_RECORDED",
            refund.getRequestedBy().value(),
            ActorType.CLIENT_APPLICATION,
            null,
            refund.getStatus().name(),
            refund.getReason().value(),
            null,
            null,
            "originalType=" + originalType.name() + ",originalId=" + command.originalPaymentId(),
            now));
    if (outcome.event() != null) {
      domainEventPublisher.publishRefundSucceeded(outcome.event());
    }

    RefundView view = RefundMapping.toView(refund);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  private Money resolveAndValidateOriginalPayment(
      ApplicationId applicationId, PaymentEntityType originalType, Command command) {
    if (originalType == PaymentEntityType.PAYMENT_TRANSACTION) {
      PaymentTransaction tx =
          transactionRepository.loadForApplication(
              PaymentTransactionId.of(command.originalPaymentId()), applicationId);
      if (tx.getStatus() != TransactionStatus.SUCCEEDED) {
        throw new InvalidRefundStateException(
            "only SUCCEEDED transactions can be refunded, found " + tx.getStatus());
      }
      return tx.getAmount();
    }
    ManualPayment mp =
        manualPaymentRepository.loadForApplication(
            ManualPaymentId.of(command.originalPaymentId()), applicationId);
    if (mp.getStatus() != ManualPaymentStatus.RECORDED
        && mp.getStatus() != ManualPaymentStatus.VALIDATED) {
      throw new InvalidRefundStateException(
          "only RECORDED or VALIDATED manual payments can be refunded, found " + mp.getStatus());
    }
    return mp.getAmount();
  }

  public record EvidenceInput(String fileReference, String fileType, String uploadedBy) {}

  public record Command(
      String idempotencyKey,
      String originalPaymentType,
      UUID originalPaymentId,
      BigDecimal amount,
      String currency,
      String refundMethod,
      String reason,
      String requestedBy,
      @Nullable Boolean confirmed,
      @Nullable EvidenceInput evidence) {}
}
