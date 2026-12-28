package cm.josias.payment.application.outbound.provider;

import org.jspecify.annotations.Nullable;

public record ProviderInitResult(
    NormalizedTransactionStatus status,
    @Nullable String providerTransactionId,
    @Nullable String providerReference,
    @Nullable String redirectUrl,
    @Nullable ProviderNormalizedError error) {}
