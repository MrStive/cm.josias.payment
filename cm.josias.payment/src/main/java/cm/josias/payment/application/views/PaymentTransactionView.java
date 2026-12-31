package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PaymentTransactionView(
    UUID id,
    UUID paymentRequestId,
    String applicationId,
    String internalReference,
    String providerCode,
    String providerEnvironment,
    @Nullable String providerTransactionId,
    @Nullable String providerReference,
    String paymentMethod,
    BigDecimal amount,
    String currency,
    @Nullable BigDecimal providerFeeAmount,
    @Nullable String redirectUrl,
    String status,
    boolean uncertain,
    @Nullable String failureCode,
    @Nullable String failureReason,
    Instant initiatedAt,
    @Nullable Instant confirmedAt,
    Instant expiresAt,
    Instant updatedAt) {}
