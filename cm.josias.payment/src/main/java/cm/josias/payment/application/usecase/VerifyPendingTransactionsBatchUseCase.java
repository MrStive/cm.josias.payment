package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.views.PendingVerificationSummaryView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyId;
import cm.josias.payment.domain.reconciliation.ReconciliationSource;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Verifies a bounded batch of PENDING transactions against their provider connectors using short
 * two-phase transactions (HTTP outside DB TX). Records anomalies instead of auto-confirming on
 * amount/currency mismatches (P08).
 */
public class VerifyPendingTransactionsBatchUseCase {

  private final PaymentTransactionRepository transactionRepository;
  private final PaymentRequestRepository requestRepository;
  private final PaymentProviderRepository providerRepository;
  private final ReconciliationAnomalyRepository anomalyRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final TransactionRunner transactionRunner;
  private final Clock clock;

  public VerifyPendingTransactionsBatchUseCase(
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      ReconciliationAnomalyRepository anomalyRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      Clock clock) {
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.requestRepository = Objects.requireNonNull(requestRepository, "requestRepository");
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.anomalyRepository = Objects.requireNonNull(anomalyRepository, "anomalyRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public PendingVerificationSummaryView execute(int limit) {
    int boundedLimit = Math.max(1, Math.min(100, limit));
    List<PaymentTransaction> pending =
        transactionRunner.executeInTransaction(
            () -> transactionRepository.findPendingTransactions(boundedLimit));

    int checked = 0;
    int succeeded = 0;
    int failed = 0;
    int stillPending = 0;
    int anomalies = 0;

    for (PaymentTransaction snapshot : pending) {
      Optional<PaymentProvider> providerOpt =
          transactionRunner.executeInTransaction(
              () ->
                  providerRepository.findByCodeAndEnvironment(
                      snapshot.getProviderCode(), snapshot.getProviderEnvironment()));
      if (providerOpt.isEmpty()) {
        stillPending++;
        continue;
      }
      PaymentProvider provider = providerOpt.get();
      ProviderConnectionConfig config =
          new ProviderConnectionConfig(
              provider.getCode(),
              provider.getEnvironment(),
              provider.getBaseUrl(),
              provider.getConfigurationReference(),
              provider.isSupportsRefund(),
              provider.isSupportsStatusCheck(),
              provider.isSupportsSubaccountSplit());

      PaymentProviderGateway gateway = gatewayRegistry.resolve(provider.getCode());
      ProviderStatusResult statusResult;
      try {
        statusResult =
            gateway.checkTransactionStatus(
                config,
                new ProviderStatusQuery(
                    snapshot.getProviderTransactionId(), snapshot.getInternalReference()));
      } catch (RuntimeException ex) {
        checked++;
        stillPending++;
        continue;
      }

      checked++;
      Outcome outcome = applyResult(snapshot, statusResult);
      switch (outcome) {
        case SUCCEEDED -> succeeded++;
        case FAILED -> failed++;
        case ANOMALY -> anomalies++;
        case STILL_PENDING -> stillPending++;
      }
    }

    return new PendingVerificationSummaryView(checked, succeeded, failed, stillPending, anomalies);
  }

  private Outcome applyResult(PaymentTransaction snapshot, ProviderStatusResult statusResult) {
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          PaymentTransaction tx =
              transactionRepository.loadForApplication(
                  snapshot.getId(), snapshot.getApplicationId());
          if (tx.isTerminal()) {
            return Outcome.STILL_PENDING;
          }
          String providerCode = tx.getProviderCode().value();
          TransactionStatus prev = tx.getStatus();

          if (statusResult.status() == NormalizedTransactionStatus.SUCCEEDED) {
            if (statusResult.confirmedAmount() != null) {
              if (!statusResult.confirmedAmount().currency().equals(tx.getAmount().currency())) {
                anomalyRepository.insert(
                    ReconciliationAnomaly.detect(
                        ReconciliationAnomalyId.of(UUID.randomUUID()),
                        tx.getProviderCode(),
                        tx.getProviderEnvironment(),
                        tx.getApplicationId(),
                        tx.getId(),
                        tx.getInternalReference(),
                        statusResult.providerTransactionId(),
                        AnomalyType.CURRENCY_MISMATCH,
                        ReconciliationSource.INDIVIDUAL_VERIFICATION,
                        tx.getAmount(),
                        statusResult.confirmedAmount(),
                        prev.name(),
                        statusResult.status().name(),
                        "provider verification currency mismatch",
                        now));
                return Outcome.ANOMALY;
              }
              if (!statusResult.confirmedAmount().equalsAmount(tx.getAmount())) {
                anomalyRepository.insert(
                    ReconciliationAnomaly.detect(
                        ReconciliationAnomalyId.of(UUID.randomUUID()),
                        tx.getProviderCode(),
                        tx.getProviderEnvironment(),
                        tx.getApplicationId(),
                        tx.getId(),
                        tx.getInternalReference(),
                        statusResult.providerTransactionId(),
                        AnomalyType.AMOUNT_MISMATCH,
                        ReconciliationSource.INDIVIDUAL_VERIFICATION,
                        tx.getAmount(),
                        statusResult.confirmedAmount(),
                        prev.name(),
                        statusResult.status().name(),
                        "provider verification amount mismatch",
                        now));
                return Outcome.ANOMALY;
              }
            }

            PaymentRequest request =
                requestRepository.loadForApplication(
                    tx.getPaymentRequestId(), tx.getApplicationId());
            PaymentSucceededEvent event =
                tx.markSucceeded(
                    statusResult.providerTransactionId(),
                    statusResult.providerReference(),
                    statusResult.providerFeeAmount() == null
                        ? null
                        : statusResult.providerFeeAmount().amount(),
                    request.getExternalReference().value(),
                    request.getPayerReference().value(),
                    request.getSourceSystem() == null ? null : request.getSourceSystem().value(),
                    now);
            PaymentRequestStatus prevReq = request.getStatus();
            request.markCompleted(now);
            transactionRepository.update(tx);
            requestRepository.update(request);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    tx.getApplicationId(),
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    prev.name(),
                    TransactionStatus.SUCCEEDED.name(),
                    "RECONCILIATION_VERIFY",
                    statusResult.providerReference(),
                    "verified succeeded during batch check",
                    providerCode,
                    now));
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    tx.getApplicationId(),
                    PaymentEntityType.PAYMENT_REQUEST,
                    request.getId().value().toString(),
                    prevReq.name(),
                    PaymentRequestStatus.COMPLETED.name(),
                    "RECONCILIATION_VERIFY",
                    statusResult.providerReference(),
                    "transaction succeeded",
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    tx.getApplicationId(),
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    "TRANSACTION_SUCCEEDED",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    prev.name(),
                    TransactionStatus.SUCCEEDED.name(),
                    null,
                    statusResult.providerReference(),
                    null,
                    "source=RECONCILIATION_VERIFY",
                    now));
            domainEventPublisher.publishPaymentSucceeded(event);
            return Outcome.SUCCEEDED;
          }

          if (statusResult.status() == NormalizedTransactionStatus.FAILED) {
            PaymentRequest request =
                requestRepository.loadForApplication(
                    tx.getPaymentRequestId(), tx.getApplicationId());
            String errCode =
                statusResult.error() == null
                    ? "PROVIDER_FAILED"
                    : statusResult.error().normalizedCode();
            String errMsg =
                statusResult.error() == null
                    ? (statusResult.processorResponse() == null
                        ? "provider confirmed failure"
                        : statusResult.processorResponse())
                    : statusResult.error().safeMessage();
            PaymentFailedEvent event =
                tx.markFailed(
                    statusResult.providerTransactionId(),
                    statusResult.providerReference(),
                    errCode,
                    errMsg,
                    request.getExternalReference().value(),
                    request.getPayerReference().value(),
                    request.getSourceSystem() == null ? null : request.getSourceSystem().value(),
                    now);
            PaymentRequestStatus prevReq = request.getStatus();
            if (prevReq == PaymentRequestStatus.PROCESSING) {
              request.reopenAfterFailedAttempt(now);
              requestRepository.update(request);
            }
            transactionRepository.update(tx);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    tx.getApplicationId(),
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    prev.name(),
                    TransactionStatus.FAILED.name(),
                    "RECONCILIATION_VERIFY",
                    statusResult.providerReference(),
                    errMsg,
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    tx.getApplicationId(),
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    "TRANSACTION_FAILED",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    prev.name(),
                    TransactionStatus.FAILED.name(),
                    errMsg,
                    statusResult.providerReference(),
                    null,
                    "source=RECONCILIATION_VERIFY",
                    now));
            domainEventPublisher.publishPaymentFailed(event);
            return Outcome.FAILED;
          }

          return Outcome.STILL_PENDING;
        });
  }

  private enum Outcome {
    SUCCEEDED,
    FAILED,
    ANOMALY,
    STILL_PENDING
  }
}
