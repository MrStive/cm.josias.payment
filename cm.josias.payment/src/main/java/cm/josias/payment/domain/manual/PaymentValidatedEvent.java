package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record PaymentValidatedEvent(
    ManualPaymentId manualPaymentId,
    ApplicationId applicationId,
    @Nullable String sourceSystem,
    String externalReference,
    String payerReference,
    Money amount,
    String validatedBy,
    @Nullable String reason,
    Instant validatedAt) {}
