package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record RefundView(
    UUID id,
    String applicationId,
    String originalPaymentType,
    UUID originalPaymentId,
    String internalReference,
    String executionMode,
    String refundMethod,
    @Nullable String providerCode,
    @Nullable String providerEnvironment,
    @Nullable String providerRefundId,
    BigDecimal amount,
    String currency,
    String reason,
    String requestedBy,
    String status,
    boolean uncertain,
    @Nullable String failureCode,
    @Nullable String failureReason,
    Instant requestedAt,
    @Nullable Instant confirmedAt,
    Instant updatedAt) {}
