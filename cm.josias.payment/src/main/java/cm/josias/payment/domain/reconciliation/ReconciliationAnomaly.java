package cm.josias.payment.domain.reconciliation;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.OpaqueReference;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Traced reconciliation discrepancy between internal records and a payment provider (P08). Never
 * mutates financial transactions automatically.
 */
public class ReconciliationAnomaly {

  private final ReconciliationAnomalyId id;
  private final ProviderCode providerCode;
  private final ProviderEnvironment providerEnvironment;
  @Nullable private final ApplicationId applicationId;
  @Nullable private final PaymentTransactionId transactionId;
  @Nullable private final String internalReference;
  @Nullable private final String providerTransactionId;
  private final AnomalyType anomalyType;
  private final ReconciliationSource source;
  @Nullable private final Money expectedAmount;
  @Nullable private final Money providerAmount;
  @Nullable private final String internalStatus;
  @Nullable private final String providerStatus;
  @Nullable private final String details;
  private AnomalyResolutionStatus resolutionStatus;
  @Nullable private OpaqueReference resolvedBy;
  @Nullable private OpaqueReference resolutionNotes;
  private final Instant detectedAt;
  @Nullable private Instant resolvedAt;
  private Instant updatedAt;

  private ReconciliationAnomaly(
      ReconciliationAnomalyId id,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      @Nullable ApplicationId applicationId,
      @Nullable PaymentTransactionId transactionId,
      @Nullable String internalReference,
      @Nullable String providerTransactionId,
      AnomalyType anomalyType,
      ReconciliationSource source,
      @Nullable Money expectedAmount,
      @Nullable Money providerAmount,
      @Nullable String internalStatus,
      @Nullable String providerStatus,
      @Nullable String details,
      AnomalyResolutionStatus resolutionStatus,
      @Nullable OpaqueReference resolvedBy,
      @Nullable OpaqueReference resolutionNotes,
      Instant detectedAt,
      @Nullable Instant resolvedAt,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.providerCode = Objects.requireNonNull(providerCode, "providerCode must not be null");
    this.providerEnvironment =
        Objects.requireNonNull(providerEnvironment, "providerEnvironment must not be null");
    this.applicationId = applicationId;
    this.transactionId = transactionId;
    this.internalReference = truncate(internalReference, 100);
    this.providerTransactionId = truncate(providerTransactionId, 150);
    this.anomalyType = Objects.requireNonNull(anomalyType, "anomalyType must not be null");
    this.source = Objects.requireNonNull(source, "source must not be null");
    this.expectedAmount = expectedAmount;
    this.providerAmount = providerAmount;
    this.internalStatus = truncate(internalStatus, 30);
    this.providerStatus = truncate(providerStatus, 30);
    this.details = truncate(details, 1000);
    this.resolutionStatus =
        Objects.requireNonNull(resolutionStatus, "resolutionStatus must not be null");
    this.resolvedBy = resolvedBy;
    this.resolutionNotes = resolutionNotes;
    this.detectedAt = Objects.requireNonNull(detectedAt, "detectedAt must not be null");
    this.resolvedAt = resolvedAt;
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
  }

  public static ReconciliationAnomaly detect(
      ReconciliationAnomalyId id,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      @Nullable ApplicationId applicationId,
      @Nullable PaymentTransactionId transactionId,
      @Nullable String internalReference,
      @Nullable String providerTransactionId,
      AnomalyType anomalyType,
      ReconciliationSource source,
      @Nullable Money expectedAmount,
      @Nullable Money providerAmount,
      @Nullable String internalStatus,
      @Nullable String providerStatus,
      @Nullable String details,
      Instant detectedAt) {
    return new ReconciliationAnomaly(
        id,
        providerCode,
        providerEnvironment,
        applicationId,
        transactionId,
        internalReference,
        providerTransactionId,
        anomalyType,
        source,
        expectedAmount,
        providerAmount,
        internalStatus,
        providerStatus,
        details,
        AnomalyResolutionStatus.OPEN,
        null,
        null,
        detectedAt,
        null,
        detectedAt);
  }

  public static ReconciliationAnomaly rehydrate(
      ReconciliationAnomalyId id,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      @Nullable ApplicationId applicationId,
      @Nullable PaymentTransactionId transactionId,
      @Nullable String internalReference,
      @Nullable String providerTransactionId,
      AnomalyType anomalyType,
      ReconciliationSource source,
      @Nullable Money expectedAmount,
      @Nullable Money providerAmount,
      @Nullable String internalStatus,
      @Nullable String providerStatus,
      @Nullable String details,
      AnomalyResolutionStatus resolutionStatus,
      @Nullable String resolvedBy,
      @Nullable String resolutionNotes,
      Instant detectedAt,
      @Nullable Instant resolvedAt,
      Instant updatedAt) {
    return new ReconciliationAnomaly(
        id,
        providerCode,
        providerEnvironment,
        applicationId,
        transactionId,
        internalReference,
        providerTransactionId,
        anomalyType,
        source,
        expectedAmount,
        providerAmount,
        internalStatus,
        providerStatus,
        details,
        resolutionStatus,
        OpaqueReference.optional("resolvedBy", resolvedBy, 255),
        OpaqueReference.optional("resolutionNotes", resolutionNotes, 1000),
        detectedAt,
        resolvedAt,
        updatedAt);
  }

  public void markInReview(String actor, String notes, Instant now) {
    ensureNotFinal();
    this.resolutionStatus = AnomalyResolutionStatus.IN_REVIEW;
    this.resolvedBy = OpaqueReference.required("actor", actor, 255);
    this.resolutionNotes = OpaqueReference.required("notes", notes, 1000);
    this.updatedAt = Objects.requireNonNull(now, "now must not be null");
  }

  public void resolve(String actor, String notes, Instant now) {
    ensureNotFinal();
    this.resolutionStatus = AnomalyResolutionStatus.RESOLVED;
    this.resolvedBy = OpaqueReference.required("actor", actor, 255);
    this.resolutionNotes = OpaqueReference.required("notes", notes, 1000);
    this.resolvedAt = Objects.requireNonNull(now, "now must not be null");
    this.updatedAt = now;
  }

  public void dismiss(String actor, String notes, Instant now) {
    ensureNotFinal();
    this.resolutionStatus = AnomalyResolutionStatus.DISMISSED;
    this.resolvedBy = OpaqueReference.required("actor", actor, 255);
    this.resolutionNotes = OpaqueReference.required("notes", notes, 1000);
    this.resolvedAt = Objects.requireNonNull(now, "now must not be null");
    this.updatedAt = now;
  }

  private void ensureNotFinal() {
    if (this.resolutionStatus == AnomalyResolutionStatus.RESOLVED
        || this.resolutionStatus == AnomalyResolutionStatus.DISMISSED) {
      throw new InvalidAnomalyStateException(
          "cannot modify anomaly in final state " + this.resolutionStatus);
    }
  }

  @Nullable
  private static String truncate(@Nullable String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
  }

  public ReconciliationAnomalyId getId() {
    return id;
  }

  public ProviderCode getProviderCode() {
    return providerCode;
  }

  public ProviderEnvironment getProviderEnvironment() {
    return providerEnvironment;
  }

  @Nullable
  public ApplicationId getApplicationId() {
    return applicationId;
  }

  @Nullable
  public PaymentTransactionId getTransactionId() {
    return transactionId;
  }

  @Nullable
  public String getInternalReference() {
    return internalReference;
  }

  @Nullable
  public String getProviderTransactionId() {
    return providerTransactionId;
  }

  public AnomalyType getAnomalyType() {
    return anomalyType;
  }

  public ReconciliationSource getSource() {
    return source;
  }

  @Nullable
  public Money getExpectedAmount() {
    return expectedAmount;
  }

  @Nullable
  public Money getProviderAmount() {
    return providerAmount;
  }

  @Nullable
  public String getInternalStatus() {
    return internalStatus;
  }

  @Nullable
  public String getProviderStatus() {
    return providerStatus;
  }

  @Nullable
  public String getDetails() {
    return details;
  }

  public AnomalyResolutionStatus getResolutionStatus() {
    return resolutionStatus;
  }

  @Nullable
  public OpaqueReference getResolvedBy() {
    return resolvedBy;
  }

  @Nullable
  public OpaqueReference getResolutionNotes() {
    return resolutionNotes;
  }

  public Instant getDetectedAt() {
    return detectedAt;
  }

  @Nullable
  public Instant getResolvedAt() {
    return resolvedAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
