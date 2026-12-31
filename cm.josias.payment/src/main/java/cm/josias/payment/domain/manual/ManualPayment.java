package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.OpaqueReference;
import cm.josias.payment.domain.common.PaymentMethod;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Aggregate representing a payment received outside Payment (cash, direct bank transfer/deposit,
 * external Mobile Money transfer) per P05 / ADR 0004. External references are stored opaquely.
 */
public class ManualPayment {

  private static final Set<PaymentMethod> ALLOWED_METHODS =
      EnumSet.of(
          PaymentMethod.CASH,
          PaymentMethod.BANK_TRANSFER,
          PaymentMethod.BANK_DEPOSIT,
          PaymentMethod.ORANGE_MONEY,
          PaymentMethod.MTN_MOMO,
          PaymentMethod.OTHER_EXTERNAL);

  private final ManualPaymentId id;
  private final ApplicationId applicationId;
  private Money amount;
  private PaymentMethod paymentMethod;
  private OpaqueReference payerReference;
  private OpaqueReference externalReference;
  @Nullable private OpaqueReference sourceSystem;
  @Nullable private OpaqueReference externalTransferReference;
  private final OpaqueReference recordedBy;
  private Instant receivedAt;
  private final Instant recordedAt;
  @Nullable private OpaqueReference description;
  private ManualPaymentStatus status;
  private boolean potentialDuplicate;
  @Nullable private String duplicateWarning;
  @Nullable private OpaqueReference validatedBy;
  @Nullable private Instant validatedAt;
  @Nullable private OpaqueReference rejectedBy;
  @Nullable private Instant rejectedAt;
  @Nullable private OpaqueReference rejectionReason;
  @Nullable private OpaqueReference cancelledBy;
  @Nullable private Instant cancelledAt;
  @Nullable private OpaqueReference cancellationReason;
  private Instant updatedAt;

  private ManualPayment(
      ManualPaymentId id,
      ApplicationId applicationId,
      Money amount,
      PaymentMethod paymentMethod,
      OpaqueReference payerReference,
      OpaqueReference externalReference,
      @Nullable OpaqueReference sourceSystem,
      @Nullable OpaqueReference externalTransferReference,
      OpaqueReference recordedBy,
      Instant receivedAt,
      Instant recordedAt,
      @Nullable OpaqueReference description,
      ManualPaymentStatus status,
      boolean potentialDuplicate,
      @Nullable String duplicateWarning,
      @Nullable OpaqueReference validatedBy,
      @Nullable Instant validatedAt,
      @Nullable OpaqueReference rejectedBy,
      @Nullable Instant rejectedAt,
      @Nullable OpaqueReference rejectionReason,
      @Nullable OpaqueReference cancelledBy,
      @Nullable Instant cancelledAt,
      @Nullable OpaqueReference cancellationReason,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.applicationId = Objects.requireNonNull(applicationId, "applicationId must not be null");
    this.amount = Objects.requireNonNull(amount, "amount must not be null");
    this.paymentMethod = requireManualMethod(paymentMethod);
    this.payerReference = Objects.requireNonNull(payerReference, "payerReference must not be null");
    this.externalReference =
        Objects.requireNonNull(externalReference, "externalReference must not be null");
    this.sourceSystem = sourceSystem;
    this.externalTransferReference = externalTransferReference;
    this.recordedBy = Objects.requireNonNull(recordedBy, "recordedBy must not be null");
    this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt must not be null");
    this.recordedAt = Objects.requireNonNull(recordedAt, "recordedAt must not be null");
    this.description = description;
    this.status = Objects.requireNonNull(status, "status must not be null");
    this.potentialDuplicate = potentialDuplicate;
    this.duplicateWarning = truncate(duplicateWarning, 1000);
    this.validatedBy = validatedBy;
    this.validatedAt = validatedAt;
    this.rejectedBy = rejectedBy;
    this.rejectedAt = rejectedAt;
    this.rejectionReason = rejectionReason;
    this.cancelledBy = cancelledBy;
    this.cancelledAt = cancelledAt;
    this.cancellationReason = cancellationReason;
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
  }

  public static boolean isManualMethod(PaymentMethod method) {
    return method != null && ALLOWED_METHODS.contains(method);
  }

  public static RecordOutcome record(
      ManualPaymentId id,
      ApplicationId applicationId,
      Money amount,
      PaymentMethod paymentMethod,
      String payerReference,
      String externalReference,
      @Nullable String sourceSystem,
      @Nullable String externalTransferReference,
      String recordedBy,
      Instant receivedAt,
      @Nullable String description,
      boolean requiresValidation,
      boolean potentialDuplicate,
      @Nullable String duplicateWarning,
      Instant recordedAt) {
    Money positiveAmount = Money.positive(amount.amount(), amount.currency());
    PaymentMethod validatedMethod = requireManualMethod(paymentMethod);
    ManualPaymentStatus initialStatus =
        requiresValidation ? ManualPaymentStatus.PENDING_VALIDATION : ManualPaymentStatus.RECORDED;
    ManualPayment payment =
        new ManualPayment(
            id,
            applicationId,
            positiveAmount,
            validatedMethod,
            OpaqueReference.required("payerReference", payerReference, 255),
            OpaqueReference.required("externalReference", externalReference, 255),
            OpaqueReference.optional("sourceSystem", sourceSystem, 100),
            OpaqueReference.optional("externalTransferReference", externalTransferReference, 255),
            OpaqueReference.required("recordedBy", recordedBy, 255),
            Objects.requireNonNull(receivedAt, "receivedAt must not be null"),
            Objects.requireNonNull(recordedAt, "recordedAt must not be null"),
            OpaqueReference.optional("description", description, 1000),
            initialStatus,
            potentialDuplicate,
            duplicateWarning,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            recordedAt);
    PaymentRecordedEvent event =
        new PaymentRecordedEvent(
            payment.id,
            payment.applicationId,
            payment.sourceSystem == null ? null : payment.sourceSystem.value(),
            payment.externalReference.value(),
            payment.externalTransferReference == null
                ? null
                : payment.externalTransferReference.value(),
            payment.payerReference.value(),
            payment.amount,
            payment.paymentMethod,
            payment.recordedBy.value(),
            payment.status,
            payment.potentialDuplicate,
            payment.receivedAt,
            payment.recordedAt);
    return new RecordOutcome(payment, event);
  }

  public static ManualPayment reconstitute(
      ManualPaymentId id,
      ApplicationId applicationId,
      Money amount,
      PaymentMethod paymentMethod,
      String payerReference,
      String externalReference,
      @Nullable String sourceSystem,
      @Nullable String externalTransferReference,
      String recordedBy,
      Instant receivedAt,
      Instant recordedAt,
      @Nullable String description,
      ManualPaymentStatus status,
      boolean potentialDuplicate,
      @Nullable String duplicateWarning,
      @Nullable String validatedBy,
      @Nullable Instant validatedAt,
      @Nullable String rejectedBy,
      @Nullable Instant rejectedAt,
      @Nullable String rejectionReason,
      @Nullable String cancelledBy,
      @Nullable Instant cancelledAt,
      @Nullable String cancellationReason,
      Instant updatedAt) {
    return new ManualPayment(
        id,
        applicationId,
        amount,
        paymentMethod,
        OpaqueReference.required("payerReference", payerReference, 255),
        OpaqueReference.required("externalReference", externalReference, 255),
        OpaqueReference.optional("sourceSystem", sourceSystem, 100),
        OpaqueReference.optional("externalTransferReference", externalTransferReference, 255),
        OpaqueReference.required("recordedBy", recordedBy, 255),
        receivedAt,
        recordedAt,
        OpaqueReference.optional("description", description, 1000),
        status,
        potentialDuplicate,
        duplicateWarning,
        OpaqueReference.optional("validatedBy", validatedBy, 255),
        validatedAt,
        OpaqueReference.optional("rejectedBy", rejectedBy, 255),
        rejectedAt,
        OpaqueReference.optional("rejectionReason", rejectionReason, 1000),
        OpaqueReference.optional("cancelledBy", cancelledBy, 255),
        cancelledAt,
        OpaqueReference.optional("cancellationReason", cancellationReason, 1000),
        updatedAt);
  }

  public PaymentValidatedEvent validate(String actor, @Nullable String reason, Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != ManualPaymentStatus.PENDING_VALIDATION) {
      throw new InvalidManualPaymentStateException(
          "cannot validate manual payment in state " + this.status);
    }
    OpaqueReference validatedActor = OpaqueReference.required("validatedBy", actor, 255);
    OpaqueReference optReason = OpaqueReference.optional("reason", reason, 1000);
    this.status = ManualPaymentStatus.VALIDATED;
    this.validatedBy = validatedActor;
    this.validatedAt = now;
    this.updatedAt = now;
    return new PaymentValidatedEvent(
        id,
        applicationId,
        sourceSystem == null ? null : sourceSystem.value(),
        externalReference.value(),
        payerReference.value(),
        amount,
        validatedActor.value(),
        optReason == null ? null : optReason.value(),
        now);
  }

  public PaymentRejectedEvent reject(String actor, String reason, Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != ManualPaymentStatus.PENDING_VALIDATION) {
      throw new InvalidManualPaymentStateException(
          "cannot reject manual payment in state " + this.status);
    }
    OpaqueReference rejectedActor = OpaqueReference.required("rejectedBy", actor, 255);
    OpaqueReference requiredReason = OpaqueReference.required("reason", reason, 1000);
    this.status = ManualPaymentStatus.REJECTED;
    this.rejectedBy = rejectedActor;
    this.rejectedAt = now;
    this.rejectionReason = requiredReason;
    this.updatedAt = now;
    return new PaymentRejectedEvent(
        id,
        applicationId,
        sourceSystem == null ? null : sourceSystem.value(),
        externalReference.value(),
        payerReference.value(),
        amount,
        rejectedActor.value(),
        requiredReason.value(),
        now);
  }

  public CorrectionOutcome correct(
      UUID correctionId,
      String actor,
      String reason,
      Money newAmount,
      PaymentMethod newPaymentMethod,
      String newPayerReference,
      String newExternalReference,
      @Nullable String newExternalTransferReference,
      Instant newReceivedAt,
      @Nullable String newDescription,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status == ManualPaymentStatus.REJECTED
        || this.status == ManualPaymentStatus.CANCELLED) {
      throw new InvalidManualPaymentStateException(
          "cannot correct manual payment in terminal state " + this.status);
    }
    OpaqueReference correctedActor = OpaqueReference.required("correctedBy", actor, 255);
    OpaqueReference requiredReason = OpaqueReference.required("reason", reason, 1000);
    Money validatedAmount = Money.positive(newAmount.amount(), newAmount.currency());
    PaymentMethod validatedMethod = requireManualMethod(newPaymentMethod);
    OpaqueReference validatedPayer =
        OpaqueReference.required("payerReference", newPayerReference, 255);
    OpaqueReference validatedExtRef =
        OpaqueReference.required("externalReference", newExternalReference, 255);
    OpaqueReference validatedTransferRef =
        OpaqueReference.optional("externalTransferReference", newExternalTransferReference, 255);
    OpaqueReference validatedDesc = OpaqueReference.optional("description", newDescription, 1000);
    Objects.requireNonNull(newReceivedAt, "receivedAt must not be null");

    String previousSnapshot = snapshotJson();

    this.amount = validatedAmount;
    this.paymentMethod = validatedMethod;
    this.payerReference = validatedPayer;
    this.externalReference = validatedExtRef;
    this.externalTransferReference = validatedTransferRef;
    this.receivedAt = newReceivedAt;
    this.description = validatedDesc;
    this.updatedAt = now;

    String newSnapshot = snapshotJson();

    ManualPaymentCorrection correction =
        new ManualPaymentCorrection(
            correctionId,
            id,
            applicationId,
            requiredReason.value(),
            correctedActor.value(),
            previousSnapshot,
            newSnapshot,
            now);
    PaymentRecordCorrectedEvent event =
        new PaymentRecordCorrectedEvent(
            id,
            correctionId,
            applicationId,
            sourceSystem == null ? null : sourceSystem.value(),
            externalReference.value(),
            correctedActor.value(),
            requiredReason.value(),
            previousSnapshot,
            newSnapshot,
            now);
    return new CorrectionOutcome(correction, event);
  }

  public PaymentRecordCancelledEvent cancel(String actor, String reason, Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status == ManualPaymentStatus.REJECTED
        || this.status == ManualPaymentStatus.CANCELLED) {
      throw new InvalidManualPaymentStateException(
          "cannot cancel manual payment in state " + this.status);
    }
    OpaqueReference cancelledActor = OpaqueReference.required("cancelledBy", actor, 255);
    OpaqueReference requiredReason = OpaqueReference.required("reason", reason, 1000);
    this.status = ManualPaymentStatus.CANCELLED;
    this.cancelledBy = cancelledActor;
    this.cancelledAt = now;
    this.cancellationReason = requiredReason;
    this.updatedAt = now;
    return new PaymentRecordCancelledEvent(
        id,
        applicationId,
        sourceSystem == null ? null : sourceSystem.value(),
        externalReference.value(),
        payerReference.value(),
        amount,
        cancelledActor.value(),
        requiredReason.value(),
        now);
  }

  private String snapshotJson() {
    return "{"
        + "\"amount\":"
        + amount.amount().toPlainString()
        + ",\"currency\":\""
        + escapeJson(amount.currency().value())
        + "\",\"paymentMethod\":\""
        + escapeJson(paymentMethod.name())
        + "\",\"payerReference\":\""
        + escapeJson(payerReference.value())
        + "\",\"externalReference\":\""
        + escapeJson(externalReference.value())
        + "\",\"externalTransferReference\":"
        + (externalTransferReference == null
            ? "null"
            : "\"" + escapeJson(externalTransferReference.value()) + "\"")
        + ",\"receivedAt\":\""
        + escapeJson(receivedAt.toString())
        + "\",\"description\":"
        + (description == null ? "null" : "\"" + escapeJson(description.value()) + "\"")
        + "}";
  }

  private static String escapeJson(String value) {
    return value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r");
  }

  private static PaymentMethod requireManualMethod(PaymentMethod method) {
    Objects.requireNonNull(method, "paymentMethod must not be null");
    if (!ALLOWED_METHODS.contains(method)) {
      throw new InvalidDomainValueException(
          "paymentMethod " + method + " is not allowed for manual payments");
    }
    return method;
  }

  @Nullable
  private static String truncate(@Nullable String value, int maxLength) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
  }

  public ManualPaymentId getId() {
    return id;
  }

  public ApplicationId getApplicationId() {
    return applicationId;
  }

  public Money getAmount() {
    return amount;
  }

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public OpaqueReference getPayerReference() {
    return payerReference;
  }

  public OpaqueReference getExternalReference() {
    return externalReference;
  }

  @Nullable
  public OpaqueReference getSourceSystem() {
    return sourceSystem;
  }

  @Nullable
  public OpaqueReference getExternalTransferReference() {
    return externalTransferReference;
  }

  public OpaqueReference getRecordedBy() {
    return recordedBy;
  }

  public Instant getReceivedAt() {
    return receivedAt;
  }

  public Instant getRecordedAt() {
    return recordedAt;
  }

  @Nullable
  public OpaqueReference getDescription() {
    return description;
  }

  public ManualPaymentStatus getStatus() {
    return status;
  }

  public boolean isPotentialDuplicate() {
    return potentialDuplicate;
  }

  @Nullable
  public String getDuplicateWarning() {
    return duplicateWarning;
  }

  @Nullable
  public OpaqueReference getValidatedBy() {
    return validatedBy;
  }

  @Nullable
  public Instant getValidatedAt() {
    return validatedAt;
  }

  @Nullable
  public OpaqueReference getRejectedBy() {
    return rejectedBy;
  }

  @Nullable
  public Instant getRejectedAt() {
    return rejectedAt;
  }

  @Nullable
  public OpaqueReference getRejectionReason() {
    return rejectionReason;
  }

  @Nullable
  public OpaqueReference getCancelledBy() {
    return cancelledBy;
  }

  @Nullable
  public Instant getCancelledAt() {
    return cancelledAt;
  }

  @Nullable
  public OpaqueReference getCancellationReason() {
    return cancellationReason;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public record RecordOutcome(ManualPayment payment, PaymentRecordedEvent event) {}

  public record CorrectionOutcome(
      ManualPaymentCorrection correction, PaymentRecordCorrectedEvent event) {}
}
