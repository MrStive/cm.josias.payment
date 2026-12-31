package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ManualPaymentView(
    UUID id,
    String applicationId,
    BigDecimal amount,
    String currency,
    String paymentMethod,
    String payerReference,
    String externalReference,
    @Nullable String sourceSystem,
    @Nullable String externalTransferReference,
    String recordedBy,
    Instant receivedAt,
    Instant recordedAt,
    @Nullable String description,
    String status,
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
    Instant updatedAt) {}
