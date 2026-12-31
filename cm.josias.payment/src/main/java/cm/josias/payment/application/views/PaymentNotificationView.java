package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PaymentNotificationView(
    UUID id,
    String providerCode,
    String providerEnvironment,
    @Nullable String providerEventId,
    @Nullable String eventType,
    @Nullable String providerTransactionId,
    @Nullable String providerReference,
    @Nullable String internalReference,
    @Nullable UUID transactionId,
    @Nullable String applicationId,
    @Nullable String reportedStatus,
    @Nullable BigDecimal reportedAmount,
    @Nullable String reportedCurrency,
    boolean authenticated,
    String status,
    @Nullable String failureReason,
    int attempts,
    Instant receivedAt,
    @Nullable Instant processedAt,
    Instant updatedAt) {}
