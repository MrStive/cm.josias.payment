package cm.josias.payment.domain.common;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Policy object holding the currencies enabled for the Payment service. */
public record SupportedCurrencies(Set<CurrencyCode> codes) {

  public SupportedCurrencies {
    Objects.requireNonNull(codes, "codes must not be null");
    if (codes.isEmpty()) {
      throw new IllegalArgumentException("at least one supported currency must be configured");
    }
    codes = Set.copyOf(codes);
  }

  public static SupportedCurrencies fromCodes(Collection<String> rawCodes) {
    Objects.requireNonNull(rawCodes, "rawCodes must not be null");
    Set<CurrencyCode> parsed =
        rawCodes.stream()
            .filter(code -> code != null && !code.isBlank())
            .map(CurrencyCode::of)
            .collect(Collectors.toUnmodifiableSet());
    return new SupportedCurrencies(parsed);
  }

  public boolean isSupported(CurrencyCode currency) {
    return currency != null && codes.contains(currency);
  }

  public CurrencyCode requireSupported(CurrencyCode currency) {
    if (!isSupported(currency)) {
      throw new UnsupportedCurrencyException(
          "unsupported currency: " + (currency == null ? "null" : currency.value()));
    }
    return currency;
  }
}
