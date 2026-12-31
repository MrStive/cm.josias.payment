package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ManualPaymentReceiptView(
    UUID manualPaymentId,
    String applicationId,
    String externalReference,
    @Nullable String externalTransferReference,
    String payerReference,
    String paymentMethod,
    BigDecimal amount,
    String currency,
    String status,
    String recordedBy,
    Instant receivedAt,
    Instant recordedAt,
    @Nullable Instant validatedAt) {}
