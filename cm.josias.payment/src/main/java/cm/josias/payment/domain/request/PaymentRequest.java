package cm.josias.payment.domain.request;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.OpaqueReference;
import cm.josias.payment.domain.common.PaymentMethod;
import java.net.URI;
import java.time.Instant;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public class PaymentRequest {

  private static final int MAX_RETURN_URL_LENGTH = 500;
  private static final int MAX_SOURCE_SYSTEM_LENGTH = 100;
  private static final int MAX_SUBACCOUNT_ID_LENGTH = 100;
  private static final int MAX_DESCRIPTION_LENGTH = 1000;
  private static final int MAX_REASON_LENGTH = 1000;

  private final PaymentRequestId id;
  private final ApplicationId applicationId;
  private final Money amount;
  private final OpaqueReference payerReference;
  private final OpaqueReference externalReference;
  @Nullable private final OpaqueReference sourceSystem;
  @Nullable private final OpaqueReference description;
  @Nullable private final PaymentMethod preferredMethod;
  @Nullable private final String returnUrl;
  private final FeeBearer feeBearer;
  @Nullable private final OpaqueReference subaccountId;
  private final Instant expiresAt;
  private final Instant createdAt;
  private PaymentRequestStatus status;
  @Nullable private Instant cancelledAt;
  @Nullable private Instant expiredAt;
  @Nullable private String cancellationReason;
  private Instant updatedAt;

  private PaymentRequest(
      PaymentRequestId id,
      ApplicationId applicationId,
      Money amount,
      OpaqueReference payerReference,
      OpaqueReference externalReference,
      @Nullable OpaqueReference sourceSystem,
      @Nullable OpaqueReference description,
      @Nullable PaymentMethod preferredMethod,
      @Nullable String returnUrl,
      FeeBearer feeBearer,
      @Nullable OpaqueReference subaccountId,
      PaymentRequestStatus status,
      Instant expiresAt,
      @Nullable Instant cancelledAt,
      @Nullable Instant expiredAt,
      @Nullable String cancellationReason,
      Instant createdAt,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.applicationId = Objects.requireNonNull(applicationId, "applicationId must not be null");
    this.amount = Objects.requireNonNull(amount, "amount must not be null");
    this.payerReference = Objects.requireNonNull(payerReference, "payerReference must not be null");
    this.externalReference =
        Objects.requireNonNull(externalReference, "externalReference must not be null");
    this.sourceSystem = sourceSystem;
    this.description = description;
    this.preferredMethod = preferredMethod;
    this.returnUrl = returnUrl;
    this.feeBearer = Objects.requireNonNull(feeBearer, "feeBearer must not be null");
    this.subaccountId = subaccountId;
    this.status = Objects.requireNonNull(status, "status must not be null");
    this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    this.cancelledAt = cancelledAt;
    this.expiredAt = expiredAt;
    this.cancellationReason = cancellationReason;
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
  }

  public static PaymentRequest create(
      PaymentRequestId id,
      ApplicationId applicationId,
      Money amount,
      String payerReference,
      String externalReference,
      @Nullable String sourceSystem,
      @Nullable String description,
      @Nullable PaymentMethod preferredMethod,
      @Nullable String returnUrl,
      @Nullable FeeBearer feeBearer,
      @Nullable String subaccountId,
      Instant expiresAt,
      Instant createdAt) {
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    Objects.requireNonNull(createdAt, "createdAt must not be null");
    Money positiveAmount = Money.positive(amount.amount(), amount.currency());
    if (!expiresAt.isAfter(createdAt)) {
      throw new InvalidDomainValueException("expiresAt must be strictly after createdAt");
    }
    return new PaymentRequest(
        id,
        applicationId,
        positiveAmount,
        OpaqueReference.required("payerReference", payerReference),
        OpaqueReference.required("externalReference", externalReference),
        OpaqueReference.optional("sourceSystem", sourceSystem, MAX_SOURCE_SYSTEM_LENGTH),
        OpaqueReference.optional("description", description, MAX_DESCRIPTION_LENGTH),
        preferredMethod,
        validateReturnUrl(returnUrl),
        feeBearer == null ? FeeBearer.MERCHANT : feeBearer,
        OpaqueReference.optional("subaccountId", subaccountId, MAX_SUBACCOUNT_ID_LENGTH),
        PaymentRequestStatus.OPEN,
        expiresAt,
        null,
        null,
        null,
        createdAt,
        createdAt);
  }

  public static PaymentRequest reconstitute(
      PaymentRequestId id,
      ApplicationId applicationId,
      Money amount,
      String payerReference,
      String externalReference,
      @Nullable String sourceSystem,
      @Nullable String description,
      @Nullable PaymentMethod preferredMethod,
      @Nullable String returnUrl,
      FeeBearer feeBearer,
      @Nullable String subaccountId,
      PaymentRequestStatus status,
      Instant expiresAt,
      @Nullable Instant cancelledAt,
      @Nullable Instant expiredAt,
      @Nullable String cancellationReason,
      Instant createdAt,
      Instant updatedAt) {
    return new PaymentRequest(
        id,
        applicationId,
        amount,
        OpaqueReference.required("payerReference", payerReference),
        OpaqueReference.required("externalReference", externalReference),
        OpaqueReference.optional("sourceSystem", sourceSystem, MAX_SOURCE_SYSTEM_LENGTH),
        OpaqueReference.optional("description", description, MAX_DESCRIPTION_LENGTH),
        preferredMethod,
        returnUrl,
        feeBearer,
        OpaqueReference.optional("subaccountId", subaccountId, MAX_SUBACCOUNT_ID_LENGTH),
        status,
        expiresAt,
        cancelledAt,
        expiredAt,
        cancellationReason,
        createdAt,
        updatedAt);
  }

  public boolean isOverdueAt(Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    return status == PaymentRequestStatus.OPEN && !now.isBefore(expiresAt);
  }

  public void ensureUsableForNewAttempt(Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (status == PaymentRequestStatus.EXPIRED || isOverdueAt(now)) {
      throw new PaymentRequestExpiredException();
    }
    if (status != PaymentRequestStatus.OPEN) {
      throw new InvalidPaymentRequestStateException(
          "payment request cannot accept a new attempt in state " + status);
    }
  }

  public void markProcessing(Instant now) {
    ensureUsableForNewAttempt(now);
    this.status = PaymentRequestStatus.PROCESSING;
    this.updatedAt = now;
  }

  public void reopenAfterFailedAttempt(Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (status != PaymentRequestStatus.PROCESSING) {
      throw new InvalidPaymentRequestStateException(
          "cannot reopen payment request from state " + status);
    }
    if (!now.isBefore(expiresAt)) {
      this.status = PaymentRequestStatus.EXPIRED;
      this.expiredAt = now;
    } else {
      this.status = PaymentRequestStatus.OPEN;
    }
    this.updatedAt = now;
  }

  public void markCompleted(Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (status != PaymentRequestStatus.OPEN && status != PaymentRequestStatus.PROCESSING) {
      throw new InvalidPaymentRequestStateException(
          "cannot mark payment request COMPLETED from state " + status);
    }
    this.status = PaymentRequestStatus.COMPLETED;
    this.updatedAt = now;
  }

  public PaymentCancelledEvent cancel(String reason, Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    OpaqueReference validatedReason = OpaqueReference.required("reason", reason, MAX_REASON_LENGTH);
    if (status != PaymentRequestStatus.OPEN) {
      throw new InvalidPaymentRequestStateException(
          "cannot cancel payment request in state " + status);
    }
    this.status = PaymentRequestStatus.CANCELLED;
    this.cancelledAt = now;
    this.cancellationReason = validatedReason.value();
    this.updatedAt = now;
    return new PaymentCancelledEvent(
        id,
        null,
        applicationId,
        sourceSystem == null ? null : sourceSystem.value(),
        externalReference.value(),
        payerReference.value(),
        amount,
        validatedReason.value(),
        now);
  }

  public PaymentExpiredEvent expire(Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (status != PaymentRequestStatus.OPEN) {
      throw new InvalidPaymentRequestStateException(
          "cannot expire payment request in state " + status);
    }
    if (now.isBefore(expiresAt)) {
      throw new InvalidPaymentRequestStateException(
          "cannot expire payment request before expiresAt");
    }
    this.status = PaymentRequestStatus.EXPIRED;
    this.expiredAt = now;
    this.updatedAt = now;
    return new PaymentExpiredEvent(
        id,
        null,
        applicationId,
        sourceSystem == null ? null : sourceSystem.value(),
        externalReference.value(),
        payerReference.value(),
        amount,
        "payment request validity window elapsed",
        now);
  }

  @Nullable
  private static String validateReturnUrl(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    if (raw.length() > MAX_RETURN_URL_LENGTH) {
      throw new InvalidDomainValueException(
          "returnUrl must not exceed " + MAX_RETURN_URL_LENGTH + " characters");
    }
    URI uri;
    try {
      uri = URI.create(raw.trim());
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("returnUrl must be a valid URI");
    }
    String scheme = uri.getScheme();
    if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
      throw new InvalidDomainValueException("returnUrl scheme must be http or https");
    }
    if (uri.getHost() == null || uri.getHost().isBlank()) {
      throw new InvalidDomainValueException("returnUrl must include a host");
    }
    if (uri.getUserInfo() != null && !uri.getUserInfo().isBlank()) {
      throw new InvalidDomainValueException("returnUrl must not contain embedded credentials");
    }
    return uri.toString();
  }

  public PaymentRequestId getId() {
    return id;
  }

  public ApplicationId getApplicationId() {
    return applicationId;
  }

  public Money getAmount() {
    return amount;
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
  public OpaqueReference getDescription() {
    return description;
  }

  @Nullable
  public PaymentMethod getPreferredMethod() {
    return preferredMethod;
  }

  @Nullable
  public String getReturnUrl() {
    return returnUrl;
  }

  public FeeBearer getFeeBearer() {
    return feeBearer;
  }

  @Nullable
  public OpaqueReference getSubaccountId() {
    return subaccountId;
  }

  public PaymentRequestStatus getStatus() {
    return status;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  @Nullable
  public Instant getCancelledAt() {
    return cancelledAt;
  }

  @Nullable
  public Instant getExpiredAt() {
    return expiredAt;
  }

  @Nullable
  public String getCancellationReason() {
    return cancellationReason;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
