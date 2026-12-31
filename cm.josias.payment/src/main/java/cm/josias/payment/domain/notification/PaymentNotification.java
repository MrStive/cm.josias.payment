package cm.josias.payment.domain.notification;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Raw provider webhook notification stored before business processing (P06). Never stores secret
 * authentication headers; tracks authentication status, deduplication metadata, quarantine reason,
 * and replay attempts.
 */
public class PaymentNotification {

  private final PaymentNotificationId id;
  private final ProviderCode providerCode;
  private final ProviderEnvironment providerEnvironment;
  @Nullable private String providerEventId;
  @Nullable private String eventType;
  @Nullable private String providerTransactionId;
  @Nullable private String providerReference;
  @Nullable private String internalReference;
  @Nullable private PaymentTransactionId transactionId;
  @Nullable private ApplicationId applicationId;
  @Nullable private String reportedStatus;
  @Nullable private Money reportedAmount;
  private boolean authenticated;
  private NotificationStatus status;
  private final String payloadHash;
  private final String rawPayload;
  @Nullable private String failureReason;
  private int attempts;
  private final Instant receivedAt;
  @Nullable private Instant processedAt;
  private Instant updatedAt;

  private PaymentNotification(
      PaymentNotificationId id,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      @Nullable String providerEventId,
      @Nullable String eventType,
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      @Nullable String internalReference,
      @Nullable PaymentTransactionId transactionId,
      @Nullable ApplicationId applicationId,
      @Nullable String reportedStatus,
      @Nullable Money reportedAmount,
      boolean authenticated,
      NotificationStatus status,
      String payloadHash,
      String rawPayload,
      @Nullable String failureReason,
      int attempts,
      Instant receivedAt,
      @Nullable Instant processedAt,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.providerCode = Objects.requireNonNull(providerCode, "providerCode must not be null");
    this.providerEnvironment =
        Objects.requireNonNull(providerEnvironment, "providerEnvironment must not be null");
    this.providerEventId = normalizeOptional(providerEventId, 150);
    this.eventType = normalizeOptional(eventType, 100);
    this.providerTransactionId = normalizeOptional(providerTransactionId, 150);
    this.providerReference = normalizeOptional(providerReference, 150);
    this.internalReference = normalizeOptional(internalReference, 100);
    this.transactionId = transactionId;
    this.applicationId = applicationId;
    this.reportedStatus = normalizeOptional(reportedStatus, 30);
    this.reportedAmount = reportedAmount;
    this.authenticated = authenticated;
    this.status = Objects.requireNonNull(status, "status must not be null");
    this.payloadHash = requireNonBlank(payloadHash, "payloadHash", 64);
    this.rawPayload = Objects.requireNonNull(rawPayload, "rawPayload must not be null");
    this.failureReason = normalizeOptional(failureReason, 1000);
    this.attempts = Math.max(0, attempts);
    this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt must not be null");
    this.processedAt = processedAt;
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
  }

  public static PaymentNotification receiveRaw(
      PaymentNotificationId id,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      String payloadHash,
      String rawPayload,
      Instant receivedAt) {
    return new PaymentNotification(
        id,
        providerCode,
        providerEnvironment,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        false,
        NotificationStatus.RECEIVED,
        payloadHash,
        rawPayload,
        null,
        0,
        receivedAt,
        null,
        receivedAt);
  }

  public static PaymentNotification rehydrate(
      PaymentNotificationId id,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      @Nullable String providerEventId,
      @Nullable String eventType,
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      @Nullable String internalReference,
      @Nullable PaymentTransactionId transactionId,
      @Nullable ApplicationId applicationId,
      @Nullable String reportedStatus,
      @Nullable Money reportedAmount,
      boolean authenticated,
      NotificationStatus status,
      String payloadHash,
      String rawPayload,
      @Nullable String failureReason,
      int attempts,
      Instant receivedAt,
      @Nullable Instant processedAt,
      Instant updatedAt) {
    return new PaymentNotification(
        id,
        providerCode,
        providerEnvironment,
        providerEventId,
        eventType,
        providerTransactionId,
        providerReference,
        internalReference,
        transactionId,
        applicationId,
        reportedStatus,
        reportedAmount,
        authenticated,
        status,
        payloadHash,
        rawPayload,
        failureReason,
        attempts,
        receivedAt,
        processedAt,
        updatedAt);
  }

  public void markRejectedUnauthenticated(String reason, Instant now) {
    this.authenticated = false;
    this.status = NotificationStatus.REJECTED_UNAUTHENTICATED;
    this.failureReason = normalizeOptional(reason, 1000);
    this.attempts += 1;
    this.updatedAt = Objects.requireNonNull(now, "now must not be null");
  }

  public void recordParsedMetadata(
      @Nullable String providerEventId,
      @Nullable String eventType,
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      @Nullable String internalReference,
      @Nullable String reportedStatus,
      @Nullable Money reportedAmount,
      Instant now) {
    this.authenticated = true;
    this.providerEventId = normalizeOptional(providerEventId, 150);
    this.eventType = normalizeOptional(eventType, 100);
    this.providerTransactionId = normalizeOptional(providerTransactionId, 150);
    this.providerReference = normalizeOptional(providerReference, 150);
    this.internalReference = normalizeOptional(internalReference, 100);
    this.reportedStatus = normalizeOptional(reportedStatus, 30);
    this.reportedAmount = reportedAmount;
    this.updatedAt = Objects.requireNonNull(now, "now must not be null");
  }

  public void linkTransaction(
      PaymentTransactionId transactionId, ApplicationId applicationId, Instant now) {
    this.transactionId = Objects.requireNonNull(transactionId, "transactionId must not be null");
    this.applicationId = Objects.requireNonNull(applicationId, "applicationId must not be null");
    this.updatedAt = Objects.requireNonNull(now, "now must not be null");
  }

  public void markDuplicate(String reason, Instant now) {
    this.status = NotificationStatus.DUPLICATE;
    this.failureReason = normalizeOptional(reason, 1000);
    this.attempts += 1;
    this.processedAt = Objects.requireNonNull(now, "now must not be null");
    this.updatedAt = now;
  }

  public void markProcessed(Instant now) {
    this.status = NotificationStatus.PROCESSED;
    this.failureReason = null;
    this.attempts += 1;
    this.processedAt = Objects.requireNonNull(now, "now must not be null");
    this.updatedAt = now;
  }

  public void markQuarantined(String reason, Instant now) {
    this.status = NotificationStatus.QUARANTINED;
    this.failureReason = normalizeOptional(reason, 1000);
    this.attempts += 1;
    this.updatedAt = Objects.requireNonNull(now, "now must not be null");
  }

  public void markFailed(String reason, Instant now) {
    this.status = NotificationStatus.FAILED;
    this.failureReason = normalizeOptional(reason, 1000);
    this.attempts += 1;
    this.updatedAt = Objects.requireNonNull(now, "now must not be null");
  }

  public void prepareReplay(Instant now) {
    if (!this.authenticated) {
      throw new InvalidNotificationStateException(
          "unauthenticated notifications can never be replayed");
    }
    if (this.status != NotificationStatus.QUARANTINED && this.status != NotificationStatus.FAILED) {
      throw new InvalidNotificationStateException(
          "cannot replay notification in status " + this.status);
    }
    this.failureReason = null;
    this.updatedAt = Objects.requireNonNull(now, "now must not be null");
  }

  public PaymentNotificationId getId() {
    return id;
  }

  public ProviderCode getProviderCode() {
    return providerCode;
  }

  public ProviderEnvironment getProviderEnvironment() {
    return providerEnvironment;
  }

  @Nullable
  public String getProviderEventId() {
    return providerEventId;
  }

  @Nullable
  public String getEventType() {
    return eventType;
  }

  @Nullable
  public String getProviderTransactionId() {
    return providerTransactionId;
  }

  @Nullable
  public String getProviderReference() {
    return providerReference;
  }

  @Nullable
  public String getInternalReference() {
    return internalReference;
  }

  @Nullable
  public PaymentTransactionId getTransactionId() {
    return transactionId;
  }

  @Nullable
  public ApplicationId getApplicationId() {
    return applicationId;
  }

  @Nullable
  public String getReportedStatus() {
    return reportedStatus;
  }

  @Nullable
  public Money getReportedAmount() {
    return reportedAmount;
  }

  public boolean isAuthenticated() {
    return authenticated;
  }

  public NotificationStatus getStatus() {
    return status;
  }

  public String getPayloadHash() {
    return payloadHash;
  }

  public String getRawPayload() {
    return rawPayload;
  }

  @Nullable
  public String getFailureReason() {
    return failureReason;
  }

  public int getAttempts() {
    return attempts;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }

  @Nullable
  public Instant getProcessedAt() {
    return processedAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  private static String requireNonBlank(String value, String field, int maxLength) {
    if (value == null || value.isBlank()) {
      throw new InvalidDomainValueException(field + " must not be blank");
    }
    String trimmed = value.trim();
    if (trimmed.length() > maxLength) {
      throw new InvalidDomainValueException(field + " exceeds maximum length " + maxLength);
    }
    return trimmed;
  }

  @Nullable
  private static String normalizeOptional(@Nullable String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
  }
}
