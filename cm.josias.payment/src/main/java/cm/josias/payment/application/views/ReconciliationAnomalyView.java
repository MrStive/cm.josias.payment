package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ReconciliationAnomalyView(
    UUID id,
    String providerCode,
    String providerEnvironment,
    @Nullable String applicationId,
    @Nullable UUID transactionId,
    @Nullable String internalReference,
    @Nullable String providerTransactionId,
    String anomalyType,
    String source,
    @Nullable BigDecimal expectedAmount,
    @Nullable String expectedCurrency,
    @Nullable BigDecimal providerAmount,
    @Nullable String providerCurrency,
    @Nullable String internalStatus,
    @Nullable String providerStatus,
    @Nullable String details,
    String resolutionStatus,
    @Nullable String resolvedBy,
    @Nullable String resolutionNotes,
    Instant detectedAt,
    @Nullable Instant resolvedAt,
    Instant updatedAt) {}
