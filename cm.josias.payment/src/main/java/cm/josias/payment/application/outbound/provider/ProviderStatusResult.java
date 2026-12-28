package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.common.Money;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ProviderStatusResult(
    NormalizedTransactionStatus status,
    @Nullable String providerTransactionId,
    @Nullable String providerReference,
    @Nullable String internalReference,
    @Nullable Money confirmedAmount,
    @Nullable Money chargedAmount,
    @Nullable Money providerFeeAmount,
    @Nullable String processorResponse,
    @Nullable Instant providerCreatedAt,
    @Nullable ProviderNormalizedError error) {}
