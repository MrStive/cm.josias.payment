package cm.josias.payment.application.outbound.provider;

import org.jspecify.annotations.Nullable;

public record ProviderRefundResult(
    NormalizedTransactionStatus status,
    @Nullable String providerRefundId,
    @Nullable ProviderNormalizedError error) {}
