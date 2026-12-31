package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.domain.common.Money;
import org.jspecify.annotations.Nullable;

record StatementEntry(
    @Nullable String providerTransactionId,
    @Nullable String internalReference,
    @Nullable Money amount,
    NormalizedTransactionStatus status) {}
