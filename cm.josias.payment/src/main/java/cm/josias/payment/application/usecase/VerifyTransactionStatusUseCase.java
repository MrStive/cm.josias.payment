package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderUnavailableException;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Verifies a non-terminal transaction against the provider connector using strict two-phase
 * transactions (HTTP call outside DB transaction).
 */
public class VerifyTransactionStatusUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentRequestRepository requestRepository;
  private final PaymentProviderRepository providerRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final TransactionRunner transactionRunner;
  private final Clock clock;

  public VerifyTransactionStatusUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      Clock clock) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.requestRepository = Objects.requireNonNull(requestRepository, "requestRepository");
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public PaymentTransactionView execute(UUID transactionId) {
    Objects.requireNonNull(transactionId, "transactionId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentTransactionId txId = PaymentTransactionId.of(transactionId);

    // Phase 1 (short TX): snapshot state & provider connection config.
    VerifyPrep prep =
        transactionRunner.executeInTransaction(
            () -> {
              PaymentTransaction tx = transactionRepository.loadForApplication(txId, applicationId);
              if (tx.isTerminal()) {
                return VerifyPrep.terminal(PaymentTransactionMapping.toView(tx));
              }
              PaymentProvider provider =
                  providerRepository
                      .findByCodeAndEnvironment(tx.getProviderCode(), tx.getProviderEnvironment())
                      .orElseThrow(
                          () ->
                              new PaymentProviderUnavailableException(
                                  "provider configuration missing for " + tx.getProviderCode()));
              ProviderConnectionConfig config =
                  new ProviderConnectionConfig(
                      provider.getCode(),
                      provider.getEnvironment(),
                      provider.getBaseUrl(),
                      provider.getConfigurationReference(),
                      provider.isSupportsRefund(),
                      provider.isSupportsStatusCheck(),
                      provider.isSupportsSubaccountSplit());
              ProviderStatusQuery query =
                  new ProviderStatusQuery(tx.getProviderTransactionId(), tx.getInternalReference());
              return VerifyPrep.proceed(config, query);
            });

    if (prep.terminalView() != null) {
      return prep.terminalView();
    }

    // Remote verification call strictly OUTSIDE any database transaction.
    PaymentProviderGateway gateway =
        gatewayRegistry.resolve(prep.connectionConfig().providerCode());
    ProviderStatusResult statusResult =
        gateway.checkTransactionStatus(prep.connectionConfig(), prep.query());

    // Phase 2 (short TX): apply verified outcome only if transaction is still non-terminal.
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          PaymentTransaction tx = transactionRepository.loadForApplication(txId, applicationId);
          if (tx.isTerminal()) {
            return PaymentTransactionMapping.toView(tx);
          }
          PaymentRequest request =
              requestRepository.loadForApplication(tx.getPaymentRequestId(), applicationId);
          String providerCode = tx.getProviderCode().value();
          TransactionStatus prevStatus = tx.getStatus();

          if (statusResult.status() == NormalizedTransactionStatus.SUCCEEDED) {
            if (statusResult.confirmedAmount() != null
                && !sameMoney(statusResult.confirmedAmount(), tx.getAmount())) {
              auditLogger.log(
                  new PaymentAuditEntry(
                      UUID.randomUUID(),
                      applicationId,
                      PaymentEntityType.PAYMENT_TRANSACTION,
                      tx.getId().value().toString(),
                      "TRANSACTION_VERIFICATION_MISMATCH",
                      providerCode,
                      ActorType.PAYMENT_PROVIDER,
                      prevStatus.name(),
                      prevStatus.name(),
                      "provider confirmed amount or currency mismatch",
                      statusResult.providerReference(),
                      null,
                      "expected="
                          + tx.getAmount().amount().toPlainString()
                          + " "
                          + tx.getAmount().currency().value()
                          + ",actual="
                          + statusResult.confirmedAmount().amount().toPlainString()
                          + " "
                          + statusResult.confirmedAmount().currency().value(),
                      now));
              return PaymentTransactionMapping.toView(tx);
            }
            PaymentSucceededEvent succeededEvent =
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
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    prevStatus.name(),
                    TransactionStatus.SUCCEEDED.name(),
                    "PROVIDER_VERIFY",
                    statusResult.providerReference(),
                    "verified succeeded with provider",
                    providerCode,
                    now));
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_REQUEST,
                    request.getId().value().toString(),
                    prevReq.name(),
                    PaymentRequestStatus.COMPLETED.name(),
                    "PROVIDER_VERIFY",
                    statusResult.providerReference(),
                    "transaction succeeded",
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    "TRANSACTION_SUCCEEDED",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    prevStatus.name(),
                    TransactionStatus.SUCCEEDED.name(),
                    null,
                    statusResult.providerReference(),
                    null,
                    null,
                    now));
            domainEventPublisher.publishPaymentSucceeded(succeededEvent);
          } else if (statusResult.status() == NormalizedTransactionStatus.FAILED) {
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
            PaymentFailedEvent failedEvent =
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
              statusHistoryRepository.append(
                  new PaymentStatusChange(
                      UUID.randomUUID(),
                      applicationId,
                      PaymentEntityType.PAYMENT_REQUEST,
                      request.getId().value().toString(),
                      prevReq.name(),
                      request.getStatus().name(),
                      "PROVIDER_VERIFY",
                      statusResult.providerReference(),
                      errCode,
                      providerCode,
                      now));
            }
            transactionRepository.update(tx);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    prevStatus.name(),
                    TransactionStatus.FAILED.name(),
                    "PROVIDER_VERIFY",
                    statusResult.providerReference(),
                    errMsg,
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    "TRANSACTION_FAILED",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    prevStatus.name(),
                    TransactionStatus.FAILED.name(),
                    errMsg,
                    statusResult.providerReference(),
                    null,
                    "code=" + errCode,
                    now));
            domainEventPublisher.publishPaymentFailed(failedEvent);
          }

          return PaymentTransactionMapping.toView(tx);
        });
  }

  private static boolean sameMoney(
      cm.josias.payment.domain.common.Money a, cm.josias.payment.domain.common.Money b) {
    return a.currency().equals(b.currency()) && a.equalsAmount(b);
  }

  private record VerifyPrep(
      @Nullable PaymentTransactionView terminalView,
      @Nullable ProviderConnectionConfig connectionConfig,
      @Nullable ProviderStatusQuery query) {

    static VerifyPrep terminal(PaymentTransactionView view) {
      return new VerifyPrep(view, null, null);
    }

    static VerifyPrep proceed(ProviderConnectionConfig config, ProviderStatusQuery query) {
      return new VerifyPrep(null, config, query);
    }
  }
}
