package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.common.ApplicationId;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PaymentRecordCorrectedEvent(
    ManualPaymentId manualPaymentId,
    UUID correctionId,
    ApplicationId applicationId,
    @Nullable String sourceSystem,
    String externalReference,
    String correctedBy,
    String reason,
    String previousValues,
    String newValues,
    Instant correctedAt) {}
