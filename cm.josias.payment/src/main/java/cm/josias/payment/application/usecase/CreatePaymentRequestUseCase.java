package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.IsoTimestampParser;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.request.DuplicatePaymentRequestException;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class CreatePaymentRequestUseCase {

  private static final String OPERATION = "CREATE_PAYMENT_REQUEST";

  private final PaymentRequestRepository paymentRequestRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final SupportedCurrencies supportedCurrencies;
  private final ClientApplicationContext clientApplicationContext;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Duration defaultExpiration;
  private final Clock clock;
  private final Function<PaymentRequestView, String> viewSerializer;
  private final Function<String, PaymentRequestView> viewDeserializer;

  public CreatePaymentRequestUseCase(
      PaymentRequestRepository paymentRequestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      SupportedCurrencies supportedCurrencies,
      ClientApplicationContext clientApplicationContext,
      IdempotentOperationExecutor idempotentExecutor,
      Duration defaultExpiration,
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
    this.supportedCurrencies = Objects.requireNonNull(supportedCurrencies, "supportedCurrencies");
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.idempotentExecutor = Objects.requireNonNull(idempotentExecutor, "idempotentExecutor");
    this.defaultExpiration = Objects.requireNonNull(defaultExpiration, "defaultExpiration");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.viewSerializer = Objects.requireNonNull(viewSerializer, "viewSerializer");
    this.viewDeserializer = Objects.requireNonNull(viewDeserializer, "viewDeserializer");
  }

  public PaymentRequestView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    IdempotencyKey idempotencyKey = IdempotencyKey.of(command.idempotencyKey());
    String requestHash = hashCommand(command);

    return idempotentExecutor.execute(
        applicationId,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> createRequest(applicationId, command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<PaymentRequestView> createRequest(
      ApplicationId applicationId, Command command) {
    CurrencyCode currency = CurrencyCode.of(command.currency());
    supportedCurrencies.requireSupported(currency);
    Money amount = Money.positive(command.amount(), currency);
    PaymentMethod preferredMethod =
        PaymentRequestMapping.parsePreferredMethod(command.preferredMethod());
    FeeBearer feeBearer = PaymentRequestMapping.parseFeeBearer(command.feeBearer());
    Instant now = clock.instant();
    Instant expiresAt =
        (command.expiresAt() == null || command.expiresAt().isBlank())
            ? now.plus(defaultExpiration)
            : IsoTimestampParser.parseInstant("expiresAt", command.expiresAt());

    PaymentRequest request =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            applicationId,
            amount,
            command.payerReference(),
            command.externalReference(),
            command.sourceSystem(),
            command.description(),
            preferredMethod,
            command.returnUrl(),
            feeBearer,
            command.subaccountId(),
            expiresAt,
            now);

    List<PaymentRequest> existing =
        paymentRequestRepository.findActiveByApplicationAndExternalReference(
            applicationId, request.getExternalReference().value());
    for (PaymentRequest candidate : existing) {
      if (candidate.isOverdueAt(now)) {
        PaymentExpiredEvent expiredEvent = candidate.expire(now);
        paymentRequestRepository.update(candidate);
        statusHistoryRepository.append(
            new PaymentStatusChange(
                UUID.randomUUID(),
                candidate.getApplicationId(),
                PaymentEntityType.PAYMENT_REQUEST,
                candidate.getId().value().toString(),
                PaymentRequestStatus.OPEN.name(),
                PaymentRequestStatus.EXPIRED.name(),
                "EXPIRATION_SWEEP",
                null,
                expiredEvent.reason(),
                "system",
                now));
        auditLogger.log(
            new PaymentAuditEntry(
                UUID.randomUUID(),
                candidate.getApplicationId(),
                PaymentEntityType.PAYMENT_REQUEST,
                candidate.getId().value().toString(),
                "PAYMENT_REQUEST_EXPIRED",
                "system",
                ActorType.SYSTEM,
                PaymentRequestStatus.OPEN.name(),
                PaymentRequestStatus.EXPIRED.name(),
                expiredEvent.reason(),
                null,
                null,
                null,
                now));
        domainEventPublisher.publishPaymentExpired(expiredEvent);
      } else {
        throw new DuplicatePaymentRequestException();
      }
    }

    paymentRequestRepository.insert(request);

    String actor =
        clientApplicationContext.currentAuthenticatedSubject().orElse(applicationId.value());
    statusHistoryRepository.append(
        new PaymentStatusChange(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.PAYMENT_REQUEST,
            request.getId().value().toString(),
            null,
            PaymentRequestStatus.OPEN.name(),
            "CLIENT_API",
            null,
            "payment request created",
            actor,
            now));
    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            applicationId,
            PaymentEntityType.PAYMENT_REQUEST,
            request.getId().value().toString(),
            "PAYMENT_REQUEST_CREATED",
            actor,
            ActorType.CLIENT_APPLICATION,
            null,
            PaymentRequestStatus.OPEN.name(),
            null,
            null,
            null,
            "amount=" + amount.amount().toPlainString() + ",currency=" + currency.value(),
            now));

    PaymentRequestView view = PaymentRequestMapping.toView(request);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  private static String hashCommand(Command command) {
    return RequestPayloadHasher.sha256Of(
        command.amount() == null ? null : command.amount().stripTrailingZeros().toPlainString(),
        command.currency(),
        command.payerReference(),
        command.externalReference(),
        command.sourceSystem(),
        command.description(),
        command.preferredMethod(),
        command.returnUrl(),
        command.feeBearer(),
        command.subaccountId(),
        command.expiresAt());
  }

  public record Command(
      String idempotencyKey,
      BigDecimal amount,
      String currency,
      String payerReference,
      String externalReference,
      @Nullable String sourceSystem,
      @Nullable String description,
      @Nullable String preferredMethod,
      @Nullable String returnUrl,
      @Nullable String feeBearer,
      @Nullable String subaccountId,
      @Nullable String expiresAt) {}
}
