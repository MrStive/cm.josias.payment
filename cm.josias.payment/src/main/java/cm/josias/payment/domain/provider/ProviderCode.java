package cm.josias.payment.domain.provider;

import cm.josias.payment.domain.common.InvalidDomainValueException;
import java.util.Locale;
import java.util.regex.Pattern;

public record ProviderCode(String value) {

  private static final Pattern PATTERN = Pattern.compile("^[A-Z0-9_-]{2,50}$");

  public ProviderCode {
    if (value == null || value.isBlank()) {
      throw new InvalidDomainValueException("provider code must not be blank");
    }
    String normalized = value.trim().toUpperCase(Locale.ROOT);
    if (!PATTERN.matcher(normalized).matches()) {
      throw new InvalidDomainValueException(
          "provider code must match [A-Z0-9_-]{2,50}: " + value.trim());
    }
    value = normalized;
  }

  public static ProviderCode of(String value) {
    return new ProviderCode(value);
  }
}
