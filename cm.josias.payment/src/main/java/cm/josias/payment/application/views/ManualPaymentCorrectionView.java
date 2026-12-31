package cm.josias.payment.application.views;

import java.time.Instant;
import java.util.UUID;

public record ManualPaymentCorrectionView(
    UUID id,
    UUID manualPaymentId,
    String applicationId,
    String reason,
    String correctedBy,
    String previousValues,
    String newValues,
    Instant correctedAt) {}
