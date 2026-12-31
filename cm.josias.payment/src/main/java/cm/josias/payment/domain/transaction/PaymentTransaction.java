package cm.josias.payment.domain.transaction;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.OpaqueReference;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.request.PaymentCancelledEvent;
import cm.josias.payment.domain.request.PaymentExpiredEvent;
import cm.josias.payment.domain.request.PaymentRequestId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public class PaymentTransaction {

  private static final Set<PaymentMethod> ELECTRONIC_METHODS =
      EnumSet.of(
          PaymentMethod.ORANGE_MONEY,
          PaymentMethod.MTN_MOMO,
          PaymentMethod.CARD,
          PaymentMethod.BANK_TRANSFER);
  private static final int MAX_FAILURE_REASON_LENGTH = 1000;

  private final PaymentTransactionId id;
  private final PaymentRequestId paymentRequestId;
  private final ApplicationId applicationId;
  private final String internalReference;
  private final ProviderCode providerCode;
  private final ProviderEnvironment providerEnvironment;
  private final PaymentMethod paymentMethod;
  private final Money amount;
  private final Instant initiatedAt;
  private final Instant expiresAt;

  @Nullable private String providerTransactionId;
  @Nullable private String providerReference;
  @Nullable private BigDecimal providerFeeAmount;
  @Nullable private String redirectUrl;
  private TransactionStatus status;
  private boolean uncertain;
  @Nullable private String failureCode;
  @Nullable private String failureReason;
  @Nullable private Instant confirmedAt;
  private Instant updatedAt;

  private PaymentTransaction(
      PaymentTransactionId id,
      PaymentRequestId paymentRequestId,
      ApplicationId applicationId,
      String internalReference,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      PaymentMethod paymentMethod,
      Money amount,
      @Nullable BigDecimal providerFeeAmount,
      @Nullable String redirectUrl,
      TransactionStatus status,
      boolean uncertain,
      @Nullable String failureCode,
      @Nullable String failureReason,
      Instant initiatedAt,
      @Nullable Instant confirmedAt,
      Instant expiresAt,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.paymentRequestId = Objects.requireNonNull(paymentRequestId, "paymentRequestId");
    this.applicationId = Objects.requireNonNull(applicationId, "applicationId");
    this.internalReference = Objects.requireNonNull(internalReference, "internalReference");
    this.providerCode = Objects.requireNonNull(providerCode, "providerCode");
    this.providerEnvironment = Objects.requireNonNull(providerEnvironment, "providerEnvironment");
    this.providerTransactionId = providerTransactionId;
    this.providerReference = providerReference;
    this.paymentMethod = Objects.requireNonNull(paymentMethod, "paymentMethod");
    this.amount = Objects.requireNonNull(amount, "amount");
    this.providerFeeAmount = providerFeeAmount;
    this.redirectUrl = redirectUrl;
    this.status = Objects.requireNonNull(status, "status");
    this.uncertain = uncertain;
    this.failureCode = failureCode;
    this.failureReason = failureReason;
    this.initiatedAt = Objects.requireNonNull(initiatedAt, "initiatedAt");
    this.confirmedAt = confirmedAt;
    this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
  }

  public static PaymentTransaction initiate(
      PaymentTransactionId id,
      PaymentRequestId paymentRequestId,
      ApplicationId applicationId,
      String internalReference,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      PaymentMethod paymentMethod,
      Money amount,
      Instant initiatedAt,
      Instant expiresAt) {
    Objects.requireNonNull(paymentMethod, "paymentMethod must not be null");
    Objects.requireNonNull(amount, "amount must not be null");
    Objects.requireNonNull(initiatedAt, "initiatedAt must not be null");
    Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    if (!ELECTRONIC_METHODS.contains(paymentMethod)) {
      throw new InvalidDomainValueException(
          "paymentMethod " + paymentMethod + " is not an electronic payment method");
    }
    if (internalReference == null || internalReference.isBlank()) {
      throw new InvalidDomainValueException("internalReference must not be blank");
    }
    if (!expiresAt.isAfter(initiatedAt)) {
      throw new InvalidDomainValueException("expiresAt must be strictly after initiatedAt");
    }
    Money positiveAmount = Money.positive(amount.amount(), amount.currency());
    return new PaymentTransaction(
        id,
        paymentRequestId,
        applicationId,
        internalReference,
        providerCode,
        providerEnvironment,
        null,
        null,
        paymentMethod,
        positiveAmount,
        null,
        null,
        TransactionStatus.INITIATED,
        false,
        null,
        null,
        initiatedAt,
        null,
        expiresAt,
        initiatedAt);
  }

  public static PaymentTransaction reconstitute(
      PaymentTransactionId id,
      PaymentRequestId paymentRequestId,
      ApplicationId applicationId,
      String internalReference,
      ProviderCode providerCode,
      ProviderEnvironment providerEnvironment,
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      PaymentMethod paymentMethod,
      Money amount,
      @Nullable BigDecimal providerFeeAmount,
      @Nullable String redirectUrl,
      TransactionStatus status,
      boolean uncertain,
      @Nullable String failureCode,
      @Nullable String failureReason,
      Instant initiatedAt,
      @Nullable Instant confirmedAt,
      Instant expiresAt,
      Instant updatedAt) {
    return new PaymentTransaction(
        id,
        paymentRequestId,
        applicationId,
        internalReference,
        providerCode,
        providerEnvironment,
        providerTransactionId,
        providerReference,
        paymentMethod,
        amount,
        providerFeeAmount,
        redirectUrl,
        status,
        uncertain,
        failureCode,
        failureReason,
        initiatedAt,
        confirmedAt,
        expiresAt,
        updatedAt);
  }

  public static boolean isElectronicMethod(PaymentMethod method) {
    return ELECTRONIC_METHODS.contains(method);
  }

  public void markPending(
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      @Nullable String redirectUrl,
      boolean uncertain,
      @Nullable String noteCode,
      @Nullable String noteReason,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != TransactionStatus.INITIATED) {
      throw new InvalidTransactionStateException(
          "cannot transition transaction to PENDING from state " + this.status);
    }
    this.status = TransactionStatus.PENDING;
    this.uncertain = uncertain;
    applyProviderReferences(providerTransactionId, providerReference);
    if (redirectUrl != null && !redirectUrl.isBlank()) {
      this.redirectUrl = redirectUrl;
    }
    this.failureCode = noteCode;
    this.failureReason = truncate(noteReason);
    this.updatedAt = now;
  }

  public PaymentSucceededEvent markSucceeded(
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      @Nullable BigDecimal providerFeeAmount,
      String externalReference,
      String payerReference,
      @Nullable String sourceSystem,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != TransactionStatus.INITIATED && this.status != TransactionStatus.PENDING) {
      throw new InvalidTransactionStateException(
          "cannot transition transaction to SUCCEEDED from state " + this.status);
    }
    this.status = TransactionStatus.SUCCEEDED;
    this.uncertain = false;
    applyProviderReferences(providerTransactionId, providerReference);
    if (providerFeeAmount != null && providerFeeAmount.compareTo(BigDecimal.ZERO) >= 0) {
      this.providerFeeAmount = providerFeeAmount;
    }
    this.failureCode = null;
    this.failureReason = null;
    this.confirmedAt = now;
    this.updatedAt = now;
    return new PaymentSucceededEvent(
        paymentRequestId,
        id,
        applicationId,
        sourceSystem,
        externalReference,
        payerReference,
        amount,
        paymentMethod,
        providerCode,
        this.providerReference,
        this.providerFeeAmount,
        now);
  }

  public PaymentFailedEvent markFailed(
      @Nullable String providerTransactionId,
      @Nullable String providerReference,
      @Nullable String failureCode,
      @Nullable String failureReason,
      String externalReference,
      String payerReference,
      @Nullable String sourceSystem,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != TransactionStatus.INITIATED && this.status != TransactionStatus.PENDING) {
      throw new InvalidTransactionStateException(
          "cannot transition transaction to FAILED from state " + this.status);
    }
    this.status = TransactionStatus.FAILED;
    this.uncertain = false;
    applyProviderReferences(providerTransactionId, providerReference);
    this.failureCode = failureCode;
    this.failureReason = truncate(failureReason);
    this.updatedAt = now;
    return new PaymentFailedEvent(
        paymentRequestId,
        id,
        applicationId,
        sourceSystem,
        externalReference,
        payerReference,
        amount,
        paymentMethod,
        providerCode,
        this.providerReference,
        this.failureCode,
        this.failureReason,
        now);
  }

  public PaymentCancelledEvent cancel(
      String reason,
      String externalReference,
      String payerReference,
      @Nullable String sourceSystem,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    OpaqueReference validatedReason =
        OpaqueReference.required("reason", reason, MAX_FAILURE_REASON_LENGTH);
    if (this.status != TransactionStatus.PENDING) {
      throw new InvalidTransactionStateException(
          "cannot cancel transaction in state " + this.status);
    }
    this.status = TransactionStatus.CANCELLED;
    this.uncertain = false;
    this.failureReason = validatedReason.value();
    this.updatedAt = now;
    return new PaymentCancelledEvent(
        paymentRequestId,
        id.value(),
        applicationId,
        sourceSystem,
        externalReference,
        payerReference,
        amount,
        validatedReason.value(),
        now);
  }

  public PaymentExpiredEvent expire(
      String reason,
      String externalReference,
      String payerReference,
      @Nullable String sourceSystem,
      Instant now) {
    Objects.requireNonNull(now, "now must not be null");
    if (this.status != TransactionStatus.PENDING) {
      throw new InvalidTransactionStateException(
          "cannot expire transaction in state " + this.status);
    }
    this.status = TransactionStatus.EXPIRED;
    this.uncertain = false;
    this.failureReason = truncate(reason);
    this.updatedAt = now;
    return new PaymentExpiredEvent(
        paymentRequestId,
        id.value(),
        applicationId,
        sourceSystem,
        externalReference,
        payerReference,
        amount,
        this.failureReason,
        now);
  }

  public boolean isTerminal() {
    return status == TransactionStatus.SUCCEEDED
        || status == TransactionStatus.FAILED
        || status == TransactionStatus.CANCELLED
        || status == TransactionStatus.EXPIRED;
  }

  private void applyProviderReferences(
      @Nullable String newProviderTransactionId, @Nullable String newProviderReference) {
    if (newProviderTransactionId != null && !newProviderTransactionId.isBlank()) {
      this.providerTransactionId = newProviderTransactionId;
    }
    if (newProviderReference != null && !newProviderReference.isBlank()) {
      this.providerReference = newProviderReference;
    }
  }

  @Nullable
  private static String truncate(@Nullable String value) {
    if (value == null) {
      return null;
    }
    return value.length() > MAX_FAILURE_REASON_LENGTH
        ? value.substring(0, MAX_FAILURE_REASON_LENGTH)
        : value;
  }

  public PaymentTransactionId getId() {
    return id;
  }

  public PaymentRequestId getPaymentRequestId() {
    return paymentRequestId;
  }

  public ApplicationId getApplicationId() {
    return applicationId;
  }

  public String getInternalReference() {
    return internalReference;
  }

  public ProviderCode getProviderCode() {
    return providerCode;
  }

  public ProviderEnvironment getProviderEnvironment() {
    return providerEnvironment;
  }

  @Nullable
  public String getProviderTransactionId() {
    return providerTransactionId;
  }

  @Nullable
  public String getProviderReference() {
    return providerReference;
  }

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public Money getAmount() {
    return amount;
  }

  @Nullable
  public BigDecimal getProviderFeeAmount() {
    return providerFeeAmount;
  }

  @Nullable
  public String getRedirectUrl() {
    return redirectUrl;
  }

  public TransactionStatus getStatus() {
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

  public Instant getInitiatedAt() {
    return initiatedAt;
  }

  @Nullable
  public Instant getConfirmedAt() {
    return confirmedAt;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
