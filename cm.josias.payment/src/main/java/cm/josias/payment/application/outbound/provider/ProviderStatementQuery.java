package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.common.CurrencyCode;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record ProviderStatementQuery(
    LocalDate from,
    LocalDate to,
    @Nullable CurrencyCode currency,
    @Nullable NormalizedTransactionStatus status,
    int page) {}
