package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.outbound.PaymentNotificationRepository.DuplicateProviderEventException;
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
import cm.josias.payment.application.outbound.provider.RawProviderNotification;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import cm.josias.payment.application.views.WebhookAckView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.notification.PaymentNotification;
import cm.josias.payment.domain.notification.PaymentNotificationId;
import cm.josias.payment.domain.notification.UnauthenticatedWebhookException;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderNotFoundException;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Receives asynchronous provider webhooks using strict multi-phase short transactions so no
 * database transaction is held open across remote verification calls (P06 / ADR 0005).
 */
public class ReceiveProviderWebhookUseCase {

  private static final ApplicationId SYSTEM_APPLICATION_ID = ApplicationId.of("SYSTEM");
  private static final String ORIGIN_WEBHOOK = "PROVIDER_WEBHOOK";

  private final PaymentNotificationRepository notificationRepository;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentProviderRepository providerRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final PaymentAuditLogger auditLogger;
  private final TransactionRunner transactionRunner;
  private final WebhookOutcomeApplier outcomeApplier;
  private final ProviderEnvironment activeEnvironment;
  private final Clock clock;

  public ReceiveProviderWebhookUseCase(
      PaymentNotificationRepository notificationRepository,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      TransactionRunner transactionRunner,
      ProviderEnvironment activeEnvironment,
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
    this.activeEnvironment = Objects.requireNonNull(activeEnvironment, "activeEnvironment");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public WebhookAckView execute(
      String rawProviderCode, Map<String, String> headersLowercase, String rawBody) {
    ProviderCode providerCode = ProviderCode.of(rawProviderCode);
    String safeBody = rawBody == null ? "" : rawBody;
    String payloadHash = sha256Hex(safeBody);

    // Phase 1 (short TX): resolve provider and persist raw payload (never secret headers).
    Phase1Prep prep =
        transactionRunner.executeInTransaction(
            () -> {
              PaymentProvider provider =
                  providerRepository
                      .findByCodeAndEnvironment(providerCode, activeEnvironment)
                      .orElseThrow(PaymentProviderNotFoundException::new);
              Instant now = clock.instant();
              PaymentNotification notification =
                  PaymentNotification.receiveRaw(
                      PaymentNotificationId.of(UUID.randomUUID()),
                      provider.getCode(),
                      provider.getEnvironment(),
                      payloadHash,
                      safeBody,
                      now);
              notificationRepository.insert(notification);
              ProviderConnectionConfig config =
                  new ProviderConnectionConfig(
                      provider.getCode(),
                      provider.getEnvironment(),
                      provider.getBaseUrl(),
                      provider.getConfigurationReference(),
                      provider.isSupportsRefund(),
                      provider.isSupportsStatusCheck(),
                      provider.isSupportsSubaccountSplit());
              return new Phase1Prep(notification, config);
            });

    PaymentProviderGateway gateway = gatewayRegistry.resolve(providerCode);
    VerifiedProviderNotification verified =
        gateway.verifyAndParseNotification(
            prep.connectionConfig(), new RawProviderNotification(headersLowercase, safeBody));

    if (!verified.authenticated()) {
      String reason =
          verified.failureReason() == null
              ? "webhook signature verification failed"
              : verified.failureReason();
      transactionRunner.executeInTransaction(
          () -> {
            Instant now = clock.instant();
            PaymentNotification notification =
                notificationRepository.load(prep.notification().getId());
            notification.markRejectedUnauthenticated(reason, now);
            notificationRepository.update(notification);
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    SYSTEM_APPLICATION_ID,
                    PaymentEntityType.PAYMENT_NOTIFICATION,
                    notification.getId().value().toString(),
                    "WEBHOOK_REJECTED_UNAUTHENTICATED",
                    providerCode.value(),
                    ActorType.PAYMENT_PROVIDER,
                    null,
                    notification.getStatus().name(),
                    reason,
                    null,
                    null,
                    null,
                    now));
            return null;
          });
      throw new UnauthenticatedWebhookException(reason);
    }

    // Phase 2 (short TX): record metadata, deduplicate, match transaction, validate invariants.
    Phase2Result phase2;
    try {
      phase2 =
          transactionRunner.executeInTransaction(
              () ->
                  evaluateAuthenticatedNotification(
                      prep.notification().getId(), providerCode, verified));
    } catch (DuplicateProviderEventException ex) {
      return markDuplicateAndAck(
          prep.notification().getId(),
          providerCode,
          verified.providerEventId(),
          "concurrent duplicate provider event");
    }

    if (phase2.immediateAck() != null) {
      return phase2.immediateAck();
    }

    // Mandatory server-side verification OUTSIDE any DB transaction (ADR 0005).
    ProviderStatusResult statusResult;
    try {
      statusResult = gateway.checkTransactionStatus(prep.connectionConfig(), phase2.verifyQuery());
    } catch (RuntimeException ex) {
      return markVerificationFailureAndAck(
          prep.notification().getId(),
          phase2.applicationId(),
          phase2.transactionId(),
          providerCode,
          "provider verification call failed");
    }

    // Phase 3 (short TX): apply server-verified outcome and ack.
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          PaymentNotification notification =
              notificationRepository.load(prep.notification().getId());
          outcomeApplier.apply(
              notification,
              phase2.transactionId(),
              phase2.applicationId(),
              statusResult,
              ORIGIN_WEBHOOK,
              now);
          return PaymentNotificationMapping.toAckView(notification);
        });
  }

  private Phase2Result evaluateAuthenticatedNotification(
      PaymentNotificationId notificationId,
      ProviderCode providerCode,
      VerifiedProviderNotification verified) {
    Instant now = clock.instant();
    PaymentNotification notification = notificationRepository.load(notificationId);
    String notifIdStr = notificationId.value().toString();

    if (verified.failureReason() != null
        || (verified.providerTransactionId() == null && verified.internalReference() == null)) {
      String reason =
          verified.failureReason() != null
              ? verified.failureReason()
              : "missing transaction references in webhook payload";
      notification.recordParsedMetadata(
          verified.providerEventId(),
          verified.eventType(),
          verified.providerTransactionId(),
          verified.providerReference(),
          verified.internalReference(),
          verified.reportedStatus() == null ? null : verified.reportedStatus().name(),
          verified.reportedAmount(),
          now);
      notification.markQuarantined(reason, now);
      notificationRepository.update(notification);
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              SYSTEM_APPLICATION_ID,
              PaymentEntityType.PAYMENT_NOTIFICATION,
              notifIdStr,
              "WEBHOOK_QUARANTINED",
              providerCode.value(),
              ActorType.PAYMENT_PROVIDER,
              null,
              notification.getStatus().name(),
              reason,
              verified.providerReference(),
              null,
              null,
              now));
      return Phase2Result.ack(PaymentNotificationMapping.toAckView(notification));
    }

    if (verified.providerEventId() != null
        && notificationRepository.existsActiveOrProcessedEvent(
            providerCode, verified.providerEventId(), notificationId)) {
      notification.recordParsedMetadata(
          verified.providerEventId(),
          verified.eventType(),
          verified.providerTransactionId(),
          verified.providerReference(),
          verified.internalReference(),
          verified.reportedStatus() == null ? null : verified.reportedStatus().name(),
          verified.reportedAmount(),
          now);
      notification.markDuplicate("duplicate provider eventId", now);
      notificationRepository.update(notification);
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              SYSTEM_APPLICATION_ID,
              PaymentEntityType.PAYMENT_NOTIFICATION,
              notifIdStr,
              "WEBHOOK_DUPLICATE_IGNORED",
              providerCode.value(),
              ActorType.PAYMENT_PROVIDER,
              null,
              notification.getStatus().name(),
              "duplicate providerEventId=" + verified.providerEventId(),
              verified.providerReference(),
              null,
              null,
              now));
      return Phase2Result.ack(PaymentNotificationMapping.toAckView(notification));
    }

    notification.recordParsedMetadata(
        verified.providerEventId(),
        verified.eventType(),
        verified.providerTransactionId(),
        verified.providerReference(),
        verified.internalReference(),
        verified.reportedStatus() == null ? null : verified.reportedStatus().name(),
        verified.reportedAmount(),
        now);
    // Persisting parsed metadata here enforces uk_payment_notif_provider_event on concurrent races.
    notificationRepository.update(notification);

    Optional<PaymentTransaction> found =
        transactionRepository.findByProviderOrInternalReference(
            providerCode, verified.providerTransactionId(), verified.internalReference());
    if (found.isEmpty()) {
      notification.markQuarantined("unknown transaction reference", now);
      notificationRepository.update(notification);
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              SYSTEM_APPLICATION_ID,
              PaymentEntityType.PAYMENT_NOTIFICATION,
              notifIdStr,
              "WEBHOOK_QUARANTINED",
              providerCode.value(),
              ActorType.PAYMENT_PROVIDER,
              null,
              notification.getStatus().name(),
              "unknown transaction reference",
              verified.providerReference(),
              null,
              "internalRef=" + verified.internalReference(),
              now));
      return Phase2Result.ack(PaymentNotificationMapping.toAckView(notification));
    }

    PaymentTransaction tx = found.get();
    notification.linkTransaction(tx.getId(), tx.getApplicationId(), now);

    if (verified.reportedAmount() != null
        && !WebhookOutcomeApplier.sameMoney(verified.reportedAmount(), tx.getAmount())) {
      notification.markQuarantined("reported amount or currency mismatch", now);
      notificationRepository.update(notification);
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              tx.getApplicationId(),
              PaymentEntityType.PAYMENT_NOTIFICATION,
              notifIdStr,
              "WEBHOOK_AMOUNT_MISMATCH",
              providerCode.value(),
              ActorType.PAYMENT_PROVIDER,
              tx.getStatus().name(),
              tx.getStatus().name(),
              "reported amount or currency mismatch",
              verified.providerReference(),
              null,
              "expected="
                  + tx.getAmount().amount().toPlainString()
                  + " "
                  + tx.getAmount().currency().value()
                  + ",reported="
                  + verified.reportedAmount().amount().toPlainString()
                  + " "
                  + verified.reportedAmount().currency().value(),
              now));
      return Phase2Result.ack(PaymentNotificationMapping.toAckView(notification));
    }

    if (tx.isTerminal()) {
      if (tx.getStatus() == TransactionStatus.SUCCEEDED
          && verified.reportedStatus() == NormalizedTransactionStatus.FAILED) {
        notification.markQuarantined(
            "conflicting late notification for SUCCEEDED transaction", now);
        notificationRepository.update(notification);
        auditLogger.log(
            new PaymentAuditEntry(
                UUID.randomUUID(),
                tx.getApplicationId(),
                PaymentEntityType.PAYMENT_NOTIFICATION,
                notifIdStr,
                "WEBHOOK_CONFLICT_TERMINAL_STATE",
                providerCode.value(),
                ActorType.PAYMENT_PROVIDER,
                tx.getStatus().name(),
                tx.getStatus().name(),
                notification.getFailureReason(),
                verified.providerReference(),
                null,
                "txId=" + tx.getId().value(),
                now));
      } else {
        notification.markProcessed(now);
        notificationRepository.update(notification);
        auditLogger.log(
            new PaymentAuditEntry(
                UUID.randomUUID(),
                tx.getApplicationId(),
                PaymentEntityType.PAYMENT_NOTIFICATION,
                notifIdStr,
                "WEBHOOK_IGNORED_TERMINAL_STATE",
                providerCode.value(),
                ActorType.PAYMENT_PROVIDER,
                tx.getStatus().name(),
                tx.getStatus().name(),
                "transaction already terminal",
                verified.providerReference(),
                null,
                "txId=" + tx.getId().value(),
                now));
      }
      return Phase2Result.ack(PaymentNotificationMapping.toAckView(notification));
    }

    notificationRepository.update(notification);
    String effectiveProviderTxId =
        verified.providerTransactionId() != null
            ? verified.providerTransactionId()
            : tx.getProviderTransactionId();
    return Phase2Result.verify(
        tx.getId(),
        tx.getApplicationId(),
        new ProviderStatusQuery(effectiveProviderTxId, tx.getInternalReference()));
  }

  private WebhookAckView markDuplicateAndAck(
      PaymentNotificationId notificationId,
      ProviderCode providerCode,
      @Nullable String providerEventId,
      String reason) {
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          PaymentNotification notification = notificationRepository.load(notificationId);
          notification.markDuplicate(reason, now);
          notificationRepository.update(notification);
          auditLogger.log(
              new PaymentAuditEntry(
                  UUID.randomUUID(),
                  SYSTEM_APPLICATION_ID,
                  PaymentEntityType.PAYMENT_NOTIFICATION,
                  notificationId.value().toString(),
                  "WEBHOOK_DUPLICATE_IGNORED",
                  providerCode.value(),
                  ActorType.PAYMENT_PROVIDER,
                  null,
                  notification.getStatus().name(),
                  "duplicate providerEventId=" + providerEventId,
                  null,
                  null,
                  null,
                  now));
          return PaymentNotificationMapping.toAckView(notification);
        });
  }

  private WebhookAckView markVerificationFailureAndAck(
      PaymentNotificationId notificationId,
      ApplicationId applicationId,
      PaymentTransactionId txId,
      ProviderCode providerCode,
      String reason) {
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          PaymentNotification notification = notificationRepository.load(notificationId);
          notification.markFailed(reason, now);
          notificationRepository.update(notification);
          auditLogger.log(
              new PaymentAuditEntry(
                  UUID.randomUUID(),
                  applicationId,
                  PaymentEntityType.PAYMENT_NOTIFICATION,
                  notificationId.value().toString(),
                  "WEBHOOK_VERIFICATION_FAILED",
                  providerCode.value(),
                  ActorType.PAYMENT_PROVIDER,
                  null,
                  notification.getStatus().name(),
                  reason,
                  null,
                  null,
                  "txId=" + txId.value(),
                  now));
          return PaymentNotificationMapping.toAckView(notification);
        });
  }

  private static String sha256Hex(String input) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException("SHA-256 algorithm not available", ex);
    }
  }

  private record Phase1Prep(
      PaymentNotification notification, ProviderConnectionConfig connectionConfig) {}

  private record Phase2Result(
      @Nullable WebhookAckView immediateAck,
      @Nullable PaymentTransactionId transactionId,
      @Nullable ApplicationId applicationId,
      @Nullable ProviderStatusQuery verifyQuery) {

    static Phase2Result ack(WebhookAckView ack) {
      return new Phase2Result(ack, null, null, null);
    }

    static Phase2Result verify(
        PaymentTransactionId txId, ApplicationId applicationId, ProviderStatusQuery query) {
      return new Phase2Result(null, txId, applicationId, query);
    }
  }
}
