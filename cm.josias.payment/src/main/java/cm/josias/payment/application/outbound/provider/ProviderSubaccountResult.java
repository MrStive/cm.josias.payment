package cm.josias.payment.application.outbound.provider;

import org.jspecify.annotations.Nullable;

public record ProviderSubaccountResult(
    boolean success, @Nullable String subaccountId, @Nullable ProviderNormalizedError error) {}
