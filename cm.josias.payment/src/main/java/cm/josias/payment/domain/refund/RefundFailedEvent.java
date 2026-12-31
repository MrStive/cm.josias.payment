package cm.josias.payment.domain.refund;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record RefundFailedEvent(
    RefundId refundId,
    PaymentEntityType originalPaymentType,
    UUID originalPaymentId,
    ApplicationId applicationId,
    RefundExecutionMode executionMode,
    PaymentMethod refundMethod,
    @Nullable ProviderCode providerCode,
    @Nullable String providerRefundId,
    Money amount,
    String reason,
    String requestedBy,
    @Nullable String failureCode,
    @Nullable String failureReason,
    Instant failedAt) {}
