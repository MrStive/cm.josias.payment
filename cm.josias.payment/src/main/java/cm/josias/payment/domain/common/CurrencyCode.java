package cm.josias.payment.domain.common;

import java.util.Locale;
import java.util.regex.Pattern;

/** ISO-4217 3-letter currency code normalized to uppercase. */
public record CurrencyCode(String value) {

  private static final Pattern ISO_CODE = Pattern.compile("^[A-Z]{3}$");

  public CurrencyCode {
    if (value == null || value.isBlank()) {
      throw new InvalidCurrencyException("currency must not be blank");
    }
    String normalized = value.trim().toUpperCase(Locale.ROOT);
    if (!ISO_CODE.matcher(normalized).matches()) {
      throw new InvalidCurrencyException(
          "currency must be a 3-letter ISO-4217 code: " + value.trim());
    }
    value = normalized;
  }

  public static CurrencyCode of(String value) {
    return new CurrencyCode(value);
  }
}
