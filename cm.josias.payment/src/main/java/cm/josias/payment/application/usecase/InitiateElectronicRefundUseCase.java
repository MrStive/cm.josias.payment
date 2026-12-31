package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderRefundCommand;
import cm.josias.payment.application.outbound.provider.ProviderRefundResult;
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
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderUnavailableException;
import cm.josias.payment.domain.refund.InvalidRefundStateException;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundFailedEvent;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundStatus;
import cm.josias.payment.domain.refund.RefundSucceededEvent;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Initiates an electronic refund using strict two-phase short database transactions so no database
 * transaction is held open across remote provider HTTP calls (P07).
 */
public class InitiateElectronicRefundUseCase {

  private static final String OPERATION = "INITIATE_ELECTRONIC_REFUND";

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentProviderRepository providerRepository;
  private final RefundRepository refundRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final IdempotencyStore idempotencyStore;
  private final ReferenceGenerator referenceGenerator;
  private final TransactionRunner transactionRunner;
  private final Duration idempotencyTtl;
  private final Clock clock;
  private final Function<RefundView, String> viewSerializer;
  private final Function<String, RefundView> viewDeserializer;

  public InitiateElectronicRefundUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentProviderRepository providerRepository,
      RefundRepository refundRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      IdempotencyStore idempotencyStore,
      ReferenceGenerator referenceGenerator,
      TransactionRunner transactionRunner,
      Duration idempotencyTtl,
      Clock clock,
      Function<RefundView, String> viewSerializer,
      Function<String, RefundView> viewDeserializer) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.refundRepository = Objects.requireNonNull(refundRepository, "refundRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.idempotencyStore = Objects.requireNonNull(idempotencyStore, "idempotencyStore");
    this.referenceGenerator = Objects.requireNonNull(referenceGenerator, "referenceGenerator");
    this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
    this.idempotencyTtl = Objects.requireNonNull(idempotencyTtl, "idempotencyTtl");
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
            command.transactionId().toString(),
            command.amount() == null ? null : command.amount().toPlainString(),
            command.currency(),
            command.reason(),
            command.requestedBy());

    // Phase 1 (short TX): idempotency claim, balance check, persist INITIATED refund.
    Phase1Result phase1 =
        transactionRunner.executeInTransaction(
            () -> {
              Instant now = clock.instant();
              IdempotencyStore.ClaimOutcome claim =
                  idempotencyStore.claimOrLoad(
                      applicationId,
                      OPERATION,
                      idempotencyKey,
                      requestHash,
                      now,
                      now.plus(idempotencyTtl));
              if (claim instanceof IdempotencyStore.ClaimOutcome.Replay replay) {
                return Phase1Result.replay(viewDeserializer.apply(replay.responsePayload()));
              }

              PaymentTransaction tx =
                  transactionRepository.loadForApplication(
                      PaymentTransactionId.of(command.transactionId()), applicationId);
              if (tx.getStatus() != TransactionStatus.SUCCEEDED) {
                throw new InvalidRefundStateException(
                    "only SUCCEEDED transactions can be refunded, found " + tx.getStatus());
              }
              CurrencyCode currency = CurrencyCode.of(command.currency());
              if (!currency.equals(tx.getAmount().currency())) {
                throw new InvalidDomainValueException(
                    "refund currency must match original transaction currency");
              }

              BigDecimal alreadyRefundedOrReserved =
                  refundRepository.sumReservedOrConfirmedAmount(
                      applicationId, PaymentEntityType.PAYMENT_TRANSACTION, tx.getId().value());
              BigDecimal remainingRaw =
                  tx.getAmount().amount().subtract(alreadyRefundedOrReserved).max(BigDecimal.ZERO);
              Money remaining = Money.nonNegative(remainingRaw, currency);

              PaymentProvider provider =
                  providerRepository
                      .findByCodeAndEnvironment(tx.getProviderCode(), tx.getProviderEnvironment())
                      .orElseThrow(
                          () ->
                              new PaymentProviderUnavailableException(
                                  "provider configuration missing for " + tx.getProviderCode()));
              if (!provider.isActive() || !provider.isSupportsRefund()) {
                throw new PaymentProviderUnavailableException(
                    "provider " + tx.getProviderCode() + " does not support refunds");
              }

              String internalRef = "RFD-" + referenceGenerator.generateTransactionReference();
              Refund refund =
                  Refund.initiateElectronic(
                      RefundId.of(UUID.randomUUID()),
                      applicationId,
                      tx.getId().value(),
                      internalRef,
                      tx.getPaymentMethod(),
                      provider.getCode(),
                      provider.getEnvironment(),
                      Money.positive(command.amount(), currency),
                      remaining,
                      command.reason(),
                      command.requestedBy(),
                      now);
              refundRepository.insert(refund);
              statusHistoryRepository.append(
                  new PaymentStatusChange(
                      UUID.randomUUID(),
                      applicationId,
                      PaymentEntityType.REFUND,
                      refund.getId().value().toString(),
                      null,
                      RefundStatus.INITIATED.name(),
                      "CLIENT_API",
                      null,
                      refund.getReason().value(),
                      refund.getRequestedBy().value(),
                      now));

              ProviderConnectionConfig config =
                  new ProviderConnectionConfig(
                      provider.getCode(),
                      provider.getEnvironment(),
                      provider.getBaseUrl(),
                      provider.getConfigurationReference(),
                      provider.isSupportsRefund(),
                      provider.isSupportsStatusCheck(),
                      provider.isSupportsSubaccountSplit());
              String providerTxId =
                  tx.getProviderTransactionId() != null
                      ? tx.getProviderTransactionId()
                      : tx.getInternalReference();
              ProviderRefundCommand refundCommand =
                  new ProviderRefundCommand(
                      providerTxId,
                      refund.getInternalReference(),
                      refund.getAmount(),
                      refund.getReason().value());
              return Phase1Result.proceed(refund.getId(), config, refundCommand);
            });

    if (phase1.replayedView() != null) {
      return phase1.replayedView();
    }

    // Remote provider call strictly OUTSIDE any database transaction.
    PaymentProviderGateway gateway =
        gatewayRegistry.resolve(phase1.connectionConfig().providerCode());
    ProviderRefundResult result =
        gateway.initiateRefund(phase1.connectionConfig(), phase1.refundCommand());

    // Phase 2 (short TX): apply normalized provider response and complete idempotency.
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          Refund refund = refundRepository.loadForApplication(phase1.refundId(), applicationId);
          String refundIdStr = refund.getId().value().toString();
          String providerCode =
              refund.getProviderCode() == null ? "UNKNOWN" : refund.getProviderCode().value();

          if (result.status() == NormalizedTransactionStatus.FAILED) {
            String errCode =
                result.error() == null ? "PROVIDER_FAILED" : result.error().normalizedCode();
            String errMsg =
                result.error() == null ? "provider rejected refund" : result.error().safeMessage();
            RefundFailedEvent event =
                refund.markFailed(result.providerRefundId(), errCode, errMsg, now);
            refundRepository.update(refund);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.REFUND,
                    refundIdStr,
                    RefundStatus.INITIATED.name(),
                    RefundStatus.FAILED.name(),
                    "PROVIDER_INIT",
                    result.providerRefundId(),
                    errMsg,
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.REFUND,
                    refundIdStr,
                    "REFUND_FAILED",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    RefundStatus.INITIATED.name(),
                    RefundStatus.FAILED.name(),
                    errMsg,
                    result.providerRefundId(),
                    null,
                    "code=" + errCode,
                    now));
            domainEventPublisher.publishRefundFailed(event);
          } else if (result.status() == NormalizedTransactionStatus.SUCCEEDED) {
            RefundSucceededEvent event = refund.markSucceeded(result.providerRefundId(), now);
            refundRepository.update(refund);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.REFUND,
                    refundIdStr,
                    RefundStatus.INITIATED.name(),
                    RefundStatus.SUCCEEDED.name(),
                    "PROVIDER_INIT",
                    result.providerRefundId(),
                    "provider confirmed refund",
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.REFUND,
                    refundIdStr,
                    "REFUND_SUCCEEDED",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    RefundStatus.INITIATED.name(),
                    RefundStatus.SUCCEEDED.name(),
                    null,
                    result.providerRefundId(),
                    null,
                    null,
                    now));
            domainEventPublisher.publishRefundSucceeded(event);
          } else {
            boolean uncertain = result.status() == NormalizedTransactionStatus.UNCERTAIN;
            String noteCode = result.error() == null ? null : result.error().normalizedCode();
            String noteReason = result.error() == null ? null : result.error().safeMessage();
            refund.markPending(result.providerRefundId(), uncertain, noteCode, noteReason, now);
            refundRepository.update(refund);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.REFUND,
                    refundIdStr,
                    RefundStatus.INITIATED.name(),
                    RefundStatus.PENDING.name(),
                    "PROVIDER_INIT",
                    result.providerRefundId(),
                    uncertain ? "provider response uncertain" : "refund initiated",
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.REFUND,
                    refundIdStr,
                    "REFUND_INITIATED",
                    refund.getRequestedBy().value(),
                    ActorType.CLIENT_APPLICATION,
                    RefundStatus.INITIATED.name(),
                    RefundStatus.PENDING.name(),
                    noteReason,
                    result.providerRefundId(),
                    null,
                    "uncertain=" + uncertain,
                    now));
          }

          RefundView view = RefundMapping.toView(refund);
          idempotencyStore.markCompleted(
              applicationId,
              OPERATION,
              idempotencyKey,
              refundIdStr,
              viewSerializer.apply(view),
              now);
          return view;
        });
  }

  public record Command(
      String idempotencyKey,
      UUID transactionId,
      BigDecimal amount,
      String currency,
      String reason,
      String requestedBy) {}

  private record Phase1Result(
      @Nullable RefundView replayedView,
      @Nullable RefundId refundId,
      @Nullable ProviderConnectionConfig connectionConfig,
      @Nullable ProviderRefundCommand refundCommand) {

    static Phase1Result replay(RefundView view) {
      return new Phase1Result(view, null, null, null);
    }

    static Phase1Result proceed(
        RefundId refundId, ProviderConnectionConfig config, ProviderRefundCommand command) {
      return new Phase1Result(null, refundId, config, command);
    }
  }
}
