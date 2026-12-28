package cm.josias.payment.application.outbound.provider;

/** Normalized, secret-free error returned by a payment provider connector. */
public record ProviderNormalizedError(
    ProviderErrorCategory category, String normalizedCode, String safeMessage, boolean retryable) {}
