package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.common.Money;
import org.jspecify.annotations.Nullable;

public record ProviderRefundCommand(
    String providerTransactionId,
    String internalRefundReference,
    @Nullable Money amount,
    @Nullable String reason) {}
