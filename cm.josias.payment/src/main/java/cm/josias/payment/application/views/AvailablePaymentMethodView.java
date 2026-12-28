package cm.josias.payment.application.views;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** Client-facing discovery projection exposing only active, operational payment methods. */
public record AvailablePaymentMethodView(
    String paymentMethod,
    String providerCode,
    String currency,
    boolean supportsRefund,
    boolean supportsStatusCheck,
    boolean supportsSubaccountSplit,
    @Nullable BigDecimal minAmount,
    @Nullable BigDecimal maxAmount) {}
