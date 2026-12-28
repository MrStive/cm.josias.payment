package cm.josias.payment.application.views;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Technical administration projection of a payment provider (contains zero secret values). */
public record PaymentProviderView(
    UUID id,
    String code,
    String name,
    String providerType,
    String environment,
    boolean active,
    String baseUrl,
    String configurationReference,
    String authMechanism,
    List<String> supportedMethods,
    List<String> supportedCurrencies,
    boolean supportsRefund,
    boolean supportsStatusCheck,
    boolean supportsSubaccountSplit,
    @Nullable BigDecimal minAmount,
    @Nullable BigDecimal maxAmount,
    Instant createdAt,
    Instant updatedAt) {}
