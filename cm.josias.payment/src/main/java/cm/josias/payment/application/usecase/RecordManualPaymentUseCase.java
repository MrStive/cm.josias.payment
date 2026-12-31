package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.IsoTimestampParser;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.PaymentEvidence;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class RecordManualPaymentUseCase {

  private static final String OPERATION = "RECORD_MANUAL_PAYMENT";

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final PaymentEvidenceRepository evidenceRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final SupportedCurrencies supportedCurrencies;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<ManualPaymentView, String> viewSerializer;
  private final Function<String, ManualPaymentView> viewDeserializer;

  public RecordManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      PaymentEvidenceRepository evidenceRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      SupportedCurrencies supportedCurrencies,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      Function<ManualPaymentView, String> viewSerializer,
      Function<String, ManualPaymentView> viewDeserializer) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.manualPaymentRepository =
        Objects.requireNonNull(manualPaymentRepository, "manualPaymentRepository");
    this.evidenceRepository = Objects.requireNonNull(evidenceRepository, "evidenceRepository");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.supportedCurrencies = Objects.requireNonNull(supportedCurrencies, "supportedCurrencies");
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
            command.amount() == null ? null : command.amount().toPlainString(),
            command.currency(),
            command.paymentMethod(),
            command.payerReference(),
            command.externalReference(),
            command.sourceSystem(),
            command.externalTransferReference(),
            command.recordedBy(),
            command.receivedAt(),
            command.description(),
            String.valueOf(Boolean.TRUE.equals(command.requiresValidation())));
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> record(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<ManualPaymentView> record(
      ApplicationId applicationId, Command command) {
    CurrencyCode currency = CurrencyCode.of(command.currency());
    supportedCurrencies.requireSupported(currency);
    Money amount = Money.positive(command.amount(), currency);
    PaymentMethod method = ManualPaymentMapping.parseManualMethod(command.paymentMethod());
    Instant receivedAt = IsoTimestampParser.parseInstant("receivedAt", command.receivedAt());
    Instant now = clock.instant();

    // Flag potential duplicates without abusive automatic rejection (P05 §7.8).
    List<ManualPayment> potentialDuplicates =
        manualPaymentRepository.findPotentialDuplicates(
            applicationId, method, amount, command.payerReference(), command.externalReference());
    boolean hasDuplicate = !potentialDuplicates.isEmpty();
    String warning =
        hasDuplicate
            ? "similar manual payment(s) detected: "
                + potentialDuplicates.stream()
                    .limit(3)
                    .map(p -> p.getId().value().toString())
                    .reduce((a, b) -> a + "," + b)
                    .orElse("")
            : null;

    var outcome =
        ManualPayment.record(
            ManualPaymentId.of(UUID.randomUUID()),
            applicationId,
            amount,
            method,
            command.payerReference(),
            command.externalReference(),
            command.sourceSystem(),
            command.externalTransferReference(),
            command.recordedBy(),
            receivedAt,
            command.description(),
            Boolean.TRUE.equals(command.requiresValidation()),
            hasDuplicate,
            warning,
            now);
    ManualPayment payment = outcome.payment();
    manualPaymentRepository.insert(payment);

    if (command.evidences() != null) {
      for (EvidenceInput ev : command.evidences()) {
        evidenceRepository.append(
            new PaymentEvidence(
                UUID.randomUUID(),
                applicationId,
                PaymentEntityType.MANUAL_PAYMENT,
                payment.getId().value().toString(),
                ev.fileReference(),
                ev.fileType(),
                ev.uploadedBy(),
                now));
      }
    }

    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            null,
            payment.getStatus().name(),
            "CLIENT_API",
            null,
            hasDuplicate ? "recorded with duplicate warning" : "recorded",
            payment.getRecordedBy().value(),
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            "MANUAL_PAYMENT_RECORDED",
            payment.getRecordedBy().value(),
            ActorType.CLIENT_APPLICATION,
            null,
            payment.getStatus().name(),
            warning,
            payment.getExternalTransferReference() == null
                ? null
                : payment.getExternalTransferReference().value(),
            null,
            "method=" + method.name() + ",duplicate=" + hasDuplicate,
            now));
    domainEventPublisher.publishPaymentRecorded(outcome.event());

    ManualPaymentView view = ManualPaymentMapping.toView(payment);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record EvidenceInput(String fileReference, String fileType, String uploadedBy) {}

  public record Command(
      String idempotencyKey,
      BigDecimal amount,
      String currency,
      String paymentMethod,
      String payerReference,
      String externalReference,
      @Nullable String sourceSystem,
      @Nullable String externalTransferReference,
      String recordedBy,
      String receivedAt,
      @Nullable String description,
      @Nullable Boolean requiresValidation,
      @Nullable List<EvidenceInput> evidences) {}
}
