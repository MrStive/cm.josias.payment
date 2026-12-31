package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.ManualPaymentCorrectionRepository;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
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
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class CorrectManualPaymentUseCase {

  private static final String OPERATION = "CORRECT_MANUAL_PAYMENT";

  private final ClientApplicationContext clientApplicationContext;
  private final ManualPaymentRepository manualPaymentRepository;
  private final ManualPaymentCorrectionRepository correctionRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final SupportedCurrencies supportedCurrencies;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<ManualPaymentView, String> viewSerializer;
  private final Function<String, ManualPaymentView> viewDeserializer;

  public CorrectManualPaymentUseCase(
      ClientApplicationContext clientApplicationContext,
      ManualPaymentRepository manualPaymentRepository,
      ManualPaymentCorrectionRepository correctionRepository,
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
    this.correctionRepository =
        Objects.requireNonNull(correctionRepository, "correctionRepository");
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
            command.manualPaymentId().toString(),
            command.correctedBy(),
            command.reason(),
            command.amount() == null ? null : command.amount().toPlainString(),
            command.currency(),
            command.paymentMethod(),
            command.payerReference(),
            command.externalReference(),
            command.externalTransferReference(),
            command.receivedAt(),
            command.description());
    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> correct(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<ManualPaymentView> correct(
      ApplicationId applicationId, Command command) {
    CurrencyCode currency = CurrencyCode.of(command.currency());
    supportedCurrencies.requireSupported(currency);
    Money amount = Money.positive(command.amount(), currency);
    PaymentMethod method = ManualPaymentMapping.parseManualMethod(command.paymentMethod());
    Instant receivedAt = IsoTimestampParser.parseInstant("receivedAt", command.receivedAt());
    Instant now = clock.instant();

    ManualPayment payment =
        manualPaymentRepository.loadForApplication(
            ManualPaymentId.of(command.manualPaymentId()), applicationId);
    var outcome =
        payment.correct(
            UUID.randomUUID(),
            command.correctedBy(),
            command.reason(),
            amount,
            method,
            command.payerReference(),
            command.externalReference(),
            command.externalTransferReference(),
            receivedAt,
            command.description(),
            now);
    manualPaymentRepository.update(payment);
    correctionRepository.append(outcome.correction());

    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.MANUAL_PAYMENT,
            payment.getId().value().toString(),
            "MANUAL_PAYMENT_CORRECTED",
            outcome.correction().correctedBy(),
            ActorType.CLIENT_APPLICATION,
            payment.getStatus().name(),
            payment.getStatus().name(),
            outcome.correction().reason(),
            null,
            null,
            "correctionId=" + outcome.correction().id(),
            now));
    domainEventPublisher.publishPaymentRecordCorrected(outcome.event());

    ManualPaymentView view = ManualPaymentMapping.toView(payment);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  public record Command(
      String idempotencyKey,
      UUID manualPaymentId,
      String correctedBy,
      String reason,
      BigDecimal amount,
      String currency,
      String paymentMethod,
      String payerReference,
      String externalReference,
      @Nullable String externalTransferReference,
      String receivedAt,
      @Nullable String description) {}
}
