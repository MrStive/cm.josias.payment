package cm.josias.payment.domain.manual;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record PaymentRecordedEvent(
    ManualPaymentId manualPaymentId,
    ApplicationId applicationId,
    @Nullable String sourceSystem,
    String externalReference,
    @Nullable String externalTransferReference,
    String payerReference,
    Money amount,
    PaymentMethod paymentMethod,
    String recordedBy,
    ManualPaymentStatus status,
    boolean potentialDuplicate,
    Instant receivedAt,
    Instant recordedAt) {}
