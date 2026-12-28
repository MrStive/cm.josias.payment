package cm.josias.payment.application.outbound.provider;

import org.jspecify.annotations.Nullable;

public record ProviderStatusQuery(
    @Nullable String providerTransactionId, String internalReference) {}
