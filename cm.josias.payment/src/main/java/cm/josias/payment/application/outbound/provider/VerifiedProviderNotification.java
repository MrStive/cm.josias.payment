package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.common.Money;
import org.jspecify.annotations.Nullable;

public record VerifiedProviderNotification(
    boolean authenticated,
    @Nullable String eventType,
    @Nullable String providerEventId,
    @Nullable String providerTransactionId,
    @Nullable String providerReference,
    @Nullable String internalReference,
    @Nullable NormalizedTransactionStatus reportedStatus,
    @Nullable Money reportedAmount,
    @Nullable String failureReason) {

  public static VerifiedProviderNotification unauthenticated(String reason) {
    return new VerifiedProviderNotification(
        false, null, null, null, null, null, null, null, reason);
  }
}
