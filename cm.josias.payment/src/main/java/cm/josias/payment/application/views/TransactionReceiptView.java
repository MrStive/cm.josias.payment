package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TransactionReceiptView(
    UUID transactionId,
    UUID paymentRequestId,
    String applicationId,
    String internalReference,
    String externalReference,
    String payerReference,
    String paymentMethod,
    String providerCode,
    @Nullable String providerReference,
    BigDecimal amount,
    String currency,
    @Nullable BigDecimal providerFeeAmount,
    String status,
    Instant initiatedAt,
    @Nullable Instant confirmedAt) {}
