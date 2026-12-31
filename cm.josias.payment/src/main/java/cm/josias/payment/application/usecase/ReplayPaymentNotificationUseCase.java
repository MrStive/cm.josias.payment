package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.views.PaymentNotificationView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.notification.PaymentNotification;
import cm.josias.payment.domain.notification.PaymentNotificationId;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderUnavailableException;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Replays an authenticated QUARANTINED or FAILED notification using strict two-phase transactions
 * and mandatory server-side verification against the provider connector (P06).
 */
public class ReplayPaymentNotificationUseCase {

  private static final ApplicationId SYSTEM_APPLICATION_ID = ApplicationId.of("SYSTEM");
  private static final String ORIGIN_REPLAY = "PROVIDER_WEBHOOK_REPLAY";

  private final PaymentNotificationRepository notificationRepository;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentProviderRepository providerRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final PaymentAuditLogger auditLogger;
  private final TransactionRunner transactionRunner;
  private final WebhookOutcomeApplier outcomeApplier;
  private final Clock clock;

  public ReplayPaymentNotificationUseCase(
      PaymentNotificationRepository notificationRepository,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      Clock clock) {
    this.notificationRepository =
        Objects.requireNonNull(notificationRepository, "notificationRepository");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
    this.outcomeApplier =
        new WebhookOutcomeApplier(
            notificationRepository,
            transactionRepository,
            requestRepository,
            statusHistoryRepository,
            auditLogger,
            domainEventPublisher);
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public PaymentNotificationView execute(UUID rawNotificationId) {
    Objects.requireNonNull(rawNotificationId, "notificationId must not be null");
    PaymentNotificationId notificationId = PaymentNotificationId.of(rawNotificationId);

    // Phase 1 (short TX): validate replay eligibility and snapshot provider + transaction query.
    ReplayPrep prep =
        transactionRunner.executeInTransaction(
            () -> {
              Instant now = clock.instant();
              PaymentNotification notification = notificationRepository.load(notificationId);
              notification.prepareReplay(now);

              PaymentProvider provider =
                  providerRepository
                      .findByCodeAndEnvironment(
                          notification.getProviderCode(), notification.getProviderEnvironment())
                      .orElseThrow(
                          () ->
                              new PaymentProviderUnavailableException(
                                  "provider configuration missing for "
                                      + notification.getProviderCode()));

              Optional<PaymentTransaction> found =
                  notification.getTransactionId() != null && notification.getApplicationId() != null
                      ? transactionRepository.findForApplication(
                          notification.getTransactionId(), notification.getApplicationId())
                      : transactionRepository.findByProviderOrInternalReference(
                          notification.getProviderCode(),
                          notification.getProviderTransactionId(),
                          notification.getInternalReference());

              if (found.isEmpty()) {
                notification.markQuarantined("unknown transaction reference on replay", now);
                notificationRepository.update(notification);
                auditLogger.log(
                    new PaymentAuditEntry(
                        UUID.randomUUID(),
                        SYSTEM_APPLICATION_ID,
                        PaymentEntityType.PAYMENT_NOTIFICATION,
                        notificationId.value().toString(),
                        "WEBHOOK_REPLAYED",
                        notification.getProviderCode().value(),
                        ActorType.TECHNICAL_ADMIN,
                        null,
                        notification.getStatus().name(),
                        notification.getFailureReason(),
                        notification.getProviderReference(),
                        null,
                        null,
                        now));
                return ReplayPrep.done(PaymentNotificationMapping.toView(notification));
              }

              PaymentTransaction tx = found.get();
              notification.linkTransaction(tx.getId(), tx.getApplicationId(), now);

              if (notification.getReportedAmount() != null
                  && !WebhookOutcomeApplier.sameMoney(
                      notification.getReportedAmount(), tx.getAmount())) {
                notification.markQuarantined("reported amount or currency mismatch on replay", now);
                notificationRepository.update(notification);
                auditLogger.log(
                    new PaymentAuditEntry(
                        UUID.randomUUID(),
                        tx.getApplicationId(),
                        PaymentEntityType.PAYMENT_NOTIFICATION,
                        notificationId.value().toString(),
                        "WEBHOOK_REPLAYED",
                        notification.getProviderCode().value(),
                        ActorType.TECHNICAL_ADMIN,
                        null,
                        notification.getStatus().name(),
                        notification.getFailureReason(),
                        notification.getProviderReference(),
                        null,
                        null,
                        now));
                return ReplayPrep.done(PaymentNotificationMapping.toView(notification));
              }

              notificationRepository.update(notification);
              ProviderConnectionConfig config =
                  new ProviderConnectionConfig(
                      provider.getCode(),
                      provider.getEnvironment(),
                      provider.getBaseUrl(),
                      provider.getConfigurationReference(),
                      provider.isSupportsRefund(),
                      provider.isSupportsStatusCheck(),
                      provider.isSupportsSubaccountSplit());
              String effectiveProviderTxId =
                  notification.getProviderTransactionId() != null
                      ? notification.getProviderTransactionId()
                      : tx.getProviderTransactionId();
              return ReplayPrep.verify(
                  config,
                  tx.getId(),
                  tx.getApplicationId(),
                  new ProviderStatusQuery(effectiveProviderTxId, tx.getInternalReference()));
            });

    if (prep.terminalView() != null) {
      return prep.terminalView();
    }

    // Remote verification call strictly OUTSIDE any database transaction.
    PaymentProviderGateway gateway =
        gatewayRegistry.resolve(prep.connectionConfig().providerCode());
    ProviderStatusResult statusResult;
    try {
      statusResult = gateway.checkTransactionStatus(prep.connectionConfig(), prep.query());
    } catch (RuntimeException ex) {
      return transactionRunner.executeInTransaction(
          () -> {
            Instant now = clock.instant();
            PaymentNotification notification = notificationRepository.load(notificationId);
            notification.markFailed("provider verification call failed on replay", now);
            notificationRepository.update(notification);
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    prep.applicationId(),
                    PaymentEntityType.PAYMENT_NOTIFICATION,
                    notificationId.value().toString(),
                    "WEBHOOK_REPLAYED",
                    notification.getProviderCode().value(),
                    ActorType.TECHNICAL_ADMIN,
                    null,
                    notification.getStatus().name(),
                    notification.getFailureReason(),
                    notification.getProviderReference(),
                    null,
                    null,
                    now));
            return PaymentNotificationMapping.toView(notification);
          });
    }

    // Phase 2 (short TX): apply verified outcome.
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          PaymentNotification notification = notificationRepository.load(notificationId);
          outcomeApplier.apply(
              notification,
              prep.transactionId(),
              prep.applicationId(),
              statusResult,
              ORIGIN_REPLAY,
              now);
          auditLogger.log(
              new PaymentAuditEntry(
                  UUID.randomUUID(),
                  prep.applicationId(),
                  PaymentEntityType.PAYMENT_NOTIFICATION,
                  notificationId.value().toString(),
                  "WEBHOOK_REPLAYED",
                  notification.getProviderCode().value(),
                  ActorType.TECHNICAL_ADMIN,
                  null,
                  notification.getStatus().name(),
                  notification.getFailureReason(),
                  statusResult.providerReference(),
                  null,
                  "txId=" + prep.transactionId().value(),
                  now));
          return PaymentNotificationMapping.toView(notification);
        });
  }

  private record ReplayPrep(
      @Nullable PaymentNotificationView terminalView,
      @Nullable ProviderConnectionConfig connectionConfig,
      @Nullable PaymentTransactionId transactionId,
      @Nullable ApplicationId applicationId,
      @Nullable ProviderStatusQuery query) {

    static ReplayPrep done(PaymentNotificationView view) {
      return new ReplayPrep(view, null, null, null, null);
    }

    static ReplayPrep verify(
        ProviderConnectionConfig config,
        PaymentTransactionId txId,
        ApplicationId applicationId,
        ProviderStatusQuery query) {
      return new ReplayPrep(null, config, txId, applicationId, query);
    }
  }
}
