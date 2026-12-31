package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PaymentRequestView(
    UUID id,
    String applicationId,
    BigDecimal amount,
    String currency,
    String payerReference,
    String externalReference,
    @Nullable String sourceSystem,
    @Nullable String description,
    @Nullable String preferredMethod,
    @Nullable String returnUrl,
    String feeBearer,
    @Nullable String subaccountId,
    String status,
    Instant expiresAt,
    @Nullable Instant cancelledAt,
    @Nullable Instant expiredAt,
    @Nullable String cancellationReason,
    Instant createdAt,
    Instant updatedAt,
    List<PaymentAttemptSummaryView> attempts) {}
