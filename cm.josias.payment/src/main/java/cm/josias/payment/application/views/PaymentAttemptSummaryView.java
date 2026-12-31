package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PaymentAttemptSummaryView(
    UUID transactionId,
    String internalReference,
    String paymentMethod,
    @Nullable String providerCode,
    BigDecimal amount,
    String currency,
    String status,
    Instant initiatedAt,
    @Nullable Instant confirmedAt) {}
