package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.notification.PaymentNotification;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentSucceededEvent;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Shared short-transaction applier that persists the server-verified provider status onto a
 * transaction, request, status history, audit log, outbox, and notification record.
 */
final class WebhookOutcomeApplier {

  private final PaymentNotificationRepository notificationRepository;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentRequestRepository requestRepository;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;

  WebhookOutcomeApplier(
      PaymentNotificationRepository notificationRepository,
      PaymentTransactionRepository transactionRepository,
      PaymentRequestRepository requestRepository,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher) {
    this.notificationRepository = notificationRepository;
    this.transactionRepository = transactionRepository;
    this.requestRepository = requestRepository;
    this.statusHistoryRepository = statusHistoryRepository;
    this.auditLogger = auditLogger;
    this.domainEventPublisher = domainEventPublisher;
  }

  static boolean sameMoney(Money a, Money b) {
    return a.currency().equals(b.currency()) && a.equalsAmount(b);
  }

  void apply(
      PaymentNotification notification,
      PaymentTransactionId txId,
      ApplicationId applicationId,
      ProviderStatusResult statusResult,
      String origin,
      Instant now) {
    String notifRef = notification.getId().value().toString();
    String providerCode = notification.getProviderCode().value();

    if (statusResult.status() == NormalizedTransactionStatus.UNCERTAIN) {
      String reason =
          statusResult.error() == null
              ? "provider verification returned UNCERTAIN"
              : statusResult.error().safeMessage();
      notification.markFailed(reason, now);
      notificationRepository.update(notification);
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              applicationId,
              PaymentEntityType.PAYMENT_NOTIFICATION,
              notifRef,
              "WEBHOOK_VERIFICATION_FAILED",
              providerCode,
              ActorType.PAYMENT_PROVIDER,
              null,
              notification.getStatus().name(),
              reason,
              statusResult.providerReference(),
              null,
              "txId=" + txId.value(),
              now));
      return;
    }

    PaymentTransaction tx = transactionRepository.loadForApplication(txId, applicationId);
    if (tx.isTerminal()) {
      if (tx.getStatus() == TransactionStatus.SUCCEEDED
          && statusResult.status() == NormalizedTransactionStatus.FAILED) {
        notification.markQuarantined(
            "conflicting late provider status FAILED for SUCCEEDED transaction", now);
        notificationRepository.update(notification);
        auditLogger.log(
            new PaymentAuditEntry(
                UUID.randomUUID(),
                applicationId,
                PaymentEntityType.PAYMENT_NOTIFICATION,
                notifRef,
                "WEBHOOK_CONFLICT_TERMINAL_STATE",
                providerCode,
                ActorType.PAYMENT_PROVIDER,
                tx.getStatus().name(),
                tx.getStatus().name(),
                notification.getFailureReason(),
                statusResult.providerReference(),
                null,
                "txId=" + txId.value(),
                now));
        return;
      }
      notification.markProcessed(now);
      notificationRepository.update(notification);
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              applicationId,
              PaymentEntityType.PAYMENT_NOTIFICATION,
              notifRef,
              "WEBHOOK_IGNORED_TERMINAL_STATE",
              providerCode,
              ActorType.PAYMENT_PROVIDER,
              tx.getStatus().name(),
              tx.getStatus().name(),
              "transaction already terminal",
              statusResult.providerReference(),
              null,
              "txId=" + txId.value(),
              now));
      return;
    }

    if (statusResult.internalReference() != null
        && !statusResult.internalReference().isBlank()
        && !statusResult.internalReference().equals(tx.getInternalReference())) {
      notification.markQuarantined("provider verified internalReference mismatch", now);
      notificationRepository.update(notification);
      auditLogger.log(
          new PaymentAuditEntry(
              UUID.randomUUID(),
              applicationId,
              PaymentEntityType.PAYMENT_NOTIFICATION,
              notifRef,
              "WEBHOOK_VERIFICATION_MISMATCH",
              providerCode,
              ActorType.PAYMENT_PROVIDER,
              tx.getStatus().name(),
              tx.getStatus().name(),
              notification.getFailureReason(),
              statusResult.providerReference(),
              null,
              "expectedRef="
                  + tx.getInternalReference()
                  + ",actualRef="
                  + statusResult.internalReference(),
              now));
      return;
    }

    PaymentRequest request =
        requestRepository.loadForApplication(tx.getPaymentRequestId(), applicationId);
    TransactionStatus prevStatus = tx.getStatus();

    if (statusResult.status() == NormalizedTransactionStatus.SUCCEEDED) {
      if (statusResult.confirmedAmount() != null
          && !sameMoney(statusResult.confirmedAmount(), tx.getAmount())) {
        notification.markQuarantined("provider verified amount or currency mismatch", now);
        notificationRepository.update(notification);
        auditLogger.log(
            new PaymentAuditEntry(
                UUID.randomUUID(),
                applicationId,
                PaymentEntityType.PAYMENT_NOTIFICATION,
                notifRef,
                "WEBHOOK_VERIFICATION_MISMATCH",
                providerCode,
                ActorType.PAYMENT_PROVIDER,
                prevStatus.name(),
                prevStatus.name(),
                notification.getFailureReason(),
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
        return;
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
              origin,
              notifRef,
              "verified succeeded from provider webhook",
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
              origin,
              notifRef,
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
              "notificationId=" + notifRef,
              now));
      domainEventPublisher.publishPaymentSucceeded(succeededEvent);
      notification.markProcessed(now);
      notificationRepository.update(notification);
      return;
    }

    if (statusResult.status() == NormalizedTransactionStatus.FAILED) {
      String errCode =
          statusResult.error() == null ? "PROVIDER_FAILED" : statusResult.error().normalizedCode();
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
                origin,
                notifRef,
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
              origin,
              notifRef,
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
              "code=" + errCode + ",notificationId=" + notifRef,
              now));
      domainEventPublisher.publishPaymentFailed(failedEvent);
      notification.markProcessed(now);
      notificationRepository.update(notification);
      return;
    }

    // Verified status is still PENDING — acknowledge without premature confirmation.
    notification.markProcessed(now);
    notificationRepository.update(notification);
  }
}
