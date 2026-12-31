package cm.josias.payment.domain.refund;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.OpaqueReference;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Aggregate tracking electronic and manual/external refunds separately from the original payment
 * (P07). Enforces positive amount, remaining refundable balance cap, and strict state transitions.
 */
public class Refund {

  private final RefundId id;
  private final ApplicationId applicationId;
  private final PaymentEntityType originalPaymentType;
  private final UUID originalPaymentId;
  private final String internalReference;
  private final RefundExecutionMode executionMode;
  private final PaymentMethod refundMethod;
  @Nullable private final ProviderCode providerCode;
  @Nullable private final ProviderEnvironment providerEnvironment;
  private final Money amount;
  private final OpaqueReference reason;
  private final OpaqueReference requestedBy;
  private final Instant requestedAt;

  @Nullable private String providerRefundId;
  private RefundStatus status;
  private boolean uncertain;
  @Nullable private String failureCode;
  @Nullable private String failureReason;
  @Nullable private Instant confirmedAt;
  private Instant updatedAt;

  private Refund(
      RefundId id,
      ApplicationId applicationId,
      PaymentEntityType originalPaymentType,
      UUID originalPaymentId,
      String internalReference,
      RefundExecutionMode executionMode,
      PaymentMethod refundMethod,
      @Nullable ProviderCode providerCode,
      @Nullable ProviderEnvironment providerEnvironment,
      @Nullable String providerRefundId,
      Money amount,
      OpaqueReference reason,
      OpaqueReference requestedBy,
      RefundStatus status,
      boolean uncertain,
      @Nullable String failureCode,
      @Nullable String failureReason,
      Instant requestedAt,
      @Nullable Instant confirmedAt,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.applicationId = Objects.requireNonNull(applicationId, "applicationId must not be null");
    this.originalPaymentType =
        Objects.requireNonNull(originalPaymentType, "originalPaymentType must not be null");
    this.originalPaymentId =
        Objects.requireNonNull(originalPaymentId, "originalPaymentId must not be null");
    this.internalReference = requireInternalRef(internalReference);
    this.executionMode = Objects.requireNonNull(executionMode, "executionMode must not be null");
    this.refundMethod = Objects.requireNonNull(refundMethod, "refundMethod must not be null");
    this.providerCode = providerCode;
    this.providerEnvironment = providerEnvironment;
    this.providerRefundId = normalizeOptional(providerRefundId, 150);
    this.amount = Objects.requireNonNull(amount, "amount must not be null");
    this.reason = Objects.requireNonNull(reason, "reason must not be null");
    this.requestedBy = Objects.requireNonNull(requestedBy, "requestedBy must not be null");
    this.status = Objects.requireNonNull(status, "status must not be null");
    this.uncertain = uncertain;
    this.failureCode = normalizeOptional(failureCode, 100);
    this.failureReason = normalizeOptional(failureReason, 1000);
    this.requestedAt = Objects.requireNonNull(requestedAt, "requestedAt must not be null");
    this.confirmedAt = confirmedAt;
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
  }

  public static Refund initiateElectronic(
      RefundId id,
      ApplicationId applicationId,
      UUID originalTransactionId,
      String internalReference,
      PaymentMethod refundMethod,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      Money amount,
      Money remainingRefundable,
      String reason,
      String requestedBy,
      Instant requestedAt) {
    Money validatedAmount = requireWithinRemaining(amount, remainingRefundable);
    return new Refund(
        id,
        applicationId,
        PaymentEntityType.PAYMENT_TRANSACTION,
        originalTransactionId,
        internalReference,
        RefundExecutionMode.ELECTRONIC,
        refundMethod,
        Objects.requireNonNull(providerCode, "providerCode must not be null"),
        Objects.requireNonNull(providerEnvironment, "providerEnvironment must not be null"),
        null,
        validatedAmount,
        OpaqueReference.required("reason", reason, 1000),
        OpaqueReference.required("requestedBy", requestedBy, 255),
        RefundStatus.INITIATED,
        false,
        null,
        null,
        requestedAt,
        null,
        requestedAt);
  }

  public static ManualRecordOutcome recordManualExternal(
      RefundId id,
      ApplicationId applicationId,
      PaymentEntityType originalPaymentType,
      UUID originalPaymentId,
      String internalReference,
      PaymentMethod refundMethod,
      Money amount,
      Money remainingRefundable,
      String reason,
      String requestedBy,
      boolean confirmed,
      Instant requestedAt) {
    if (originalPaymentType != PaymentEntityType.PAYMENT_TRANSACTION
        && originalPaymentType != PaymentEntityType.MANUAL_PAYMENT) {
      throw new InvalidDomainValueException(
          "originalPaymentType must be PAYMENT_TRANSACTION or MANUAL_PAYMENT");
    }
    Money validatedAmount = requireWithinRemaining(amount, remainingRefundable);
    RefundStatus initialStatus = confirmed ? RefundStatus.SUCCEEDED : RefundStatus.PENDING;
    Refund refund =
        new Refund(
            id,
            applicationId,
            originalPaymentType,
            originalPaymentId,
            internalReference,
            RefundExecutionMode.MANUAL_EXTERNAL,
            refundMethod,
            null,
            null,
            null,
            validatedAmount,
            OpaqueReference.required("reason", reason, 1000),
            OpaqueReference.required("requestedBy", requestedBy, 255),
            initialStatus,
            false,
            null,
            null,
            requestedAt,
            confirmed ? requestedAt : null,
            requestedAt);
    RefundSucceededEvent event = confirmed ? refund.toSucceededEvent(requestedAt) : null;
    return new ManualRecordOutcome(refund, event);
  }

  public static Refund reconstitute(
      RefundId id,
      ApplicationId applicationId,
      PaymentEntityType originalPaymentType,
      UUID originalPaymentId,
      String internalReference,
      RefundExecutionMode executionMode,
      PaymentMethod refundMethod,
      @Nullable ProviderCode providerCode,
      @Nullable ProviderEnvironment providerEnvironment,
      @Nullable String providerRefundId,
      Money amount,
      String reason,
      String requestedBy,
      RefundStatus status,
      boolean uncertain,
      @Nullable String failureCode,
      @Nullable String failureReason,
      Instant requestedAt,
      @Nullable Instant confirmedAt,
      Instant updatedAt) {
    return new Refund(
        id,
        applicationId,
        originalPaymentType,
        originalPaymentId,
        internalReference,
        executionMode,
        refundMethod,
        providerCode,
        providerEnvironment,
        providerRefundId,
        amount,
        OpaqueReference.required("reason", reason, 1000),
        OpaqueReference.required("requestedBy", requestedBy, 255),
        status,
        uncertain,
        failureCode,
        failureReason,
        requestedAt,
        confirmedAt,
        updatedAt);
  }

  public void markPending(
      @Nullable String providerRefundId,
      boolean uncertain,
      @Nullable String noteCode,
      @Nullable String noteReason,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != RefundStatus.INITIATED) {
      throw new InvalidRefundStateException(
          "cannot transition refund to PENDING from state " + this.status);
    }
    this.status = RefundStatus.PENDING;
    this.uncertain = uncertain;
    applyProviderRefundId(providerRefundId);
    this.failureCode = normalizeOptional(noteCode, 100);
    this.failureReason = normalizeOptional(noteReason, 1000);
    this.updatedAt = now;
  }

  public RefundSucceededEvent markSucceeded(@Nullable String providerRefundId, Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != RefundStatus.INITIATED && this.status != RefundStatus.PENDING) {
      throw new InvalidRefundStateException(
          "cannot transition refund to SUCCEEDED from state " + this.status);
    }
    this.status = RefundStatus.SUCCEEDED;
    this.uncertain = false;
    applyProviderRefundId(providerRefundId);
    this.failureCode = null;
    this.failureReason = null;
    this.confirmedAt = now;
    this.updatedAt = now;
    return toSucceededEvent(now);
  }

  public RefundFailedEvent markFailed(
      @Nullable String providerRefundId,
      @Nullable String failureCode,
      @Nullable String failureReason,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != RefundStatus.INITIATED && this.status != RefundStatus.PENDING) {
      throw new InvalidRefundStateException(
          "cannot transition refund to FAILED from state " + this.status);
    }
    this.status = RefundStatus.FAILED;
    this.uncertain = false;
    applyProviderRefundId(providerRefundId);
    this.failureCode = normalizeOptional(failureCode, 100);
    this.failureReason = normalizeOptional(failureReason, 1000);
    this.updatedAt = now;
    return new RefundFailedEvent(
        id,
        originalPaymentType,
        originalPaymentId,
        applicationId,
        executionMode,
        refundMethod,
        providerCode,
        this.providerRefundId,
        amount,
        reason.value(),
        requestedBy.value(),
        this.failureCode,
        this.failureReason,
        now);
  }

  private RefundSucceededEvent toSucceededEvent(Instant confirmedAt) {
    return new RefundSucceededEvent(
        id,
        originalPaymentType,
        originalPaymentId,
        applicationId,
        executionMode,
        refundMethod,
        providerCode,
        this.providerRefundId,
        amount,
        reason.value(),
        requestedBy.value(),
        confirmedAt);
  }

  private void applyProviderRefundId(@Nullable String newId) {
    if (newId != null && !newId.isBlank()) {
      this.providerRefundId = normalizeOptional(newId, 150);
    }
  }

  private static Money requireWithinRemaining(Money requested, Money remaining) {
    Objects.requireNonNull(requested, "amount must not be null");
    Objects.requireNonNull(remaining, "remainingRefundable must not be null");
    Money positive = Money.positive(requested.amount(), requested.currency());
    if (!positive.currency().equals(remaining.currency())) {
      throw new InvalidDomainValueException("refund currency must match original payment currency");
    }
    if (positive.amount().compareTo(remaining.amount()) > 0) {
      throw new ExcessiveRefundAmountException(
          "requested refund "
              + positive.amount().toPlainString()
              + " exceeds remaining refundable balance "
              + remaining.amount().toPlainString()
              + " "
              + remaining.currency().value());
    }
    return positive;
  }

  private static String requireInternalRef(String value) {
    if (value == null || value.isBlank()) {
      throw new InvalidDomainValueException("internalReference must not be blank");
    }
    String trimmed = value.trim();
    if (trimmed.length() > 100) {
      throw new InvalidDomainValueException("internalReference exceeds maximum length 100");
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

  public RefundId getId() {
    return id;
  }

  public ApplicationId getApplicationId() {
    return applicationId;
  }

  public PaymentEntityType getOriginalPaymentType() {
    return originalPaymentType;
  }

  public UUID getOriginalPaymentId() {
    return originalPaymentId;
  }

  public String getInternalReference() {
    return internalReference;
  }

  public RefundExecutionMode getExecutionMode() {
    return executionMode;
  }

  public PaymentMethod getRefundMethod() {
    return refundMethod;
  }

  @Nullable
  public ProviderCode getProviderCode() {
    return providerCode;
  }

  @Nullable
  public ProviderEnvironment getProviderEnvironment() {
    return providerEnvironment;
  }

  @Nullable
  public String getProviderRefundId() {
    return providerRefundId;
  }

  public Money getAmount() {
    return amount;
  }

  public OpaqueReference getReason() {
    return reason;
  }

  public OpaqueReference getRequestedBy() {
    return requestedBy;
  }

  public RefundStatus getStatus() {
    return status;
  }

  public boolean isUncertain() {
    return uncertain;
  }

  @Nullable
  public String getFailureCode() {
    return failureCode;
  }

  @Nullable
  public String getFailureReason() {
    return failureReason;
  }

  public Instant getRequestedAt() {
    return requestedAt;
  }

  @Nullable
  public Instant getConfirmedAt() {
    return confirmedAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public record ManualRecordOutcome(Refund refund, @Nullable RefundSucceededEvent event) {}
}
