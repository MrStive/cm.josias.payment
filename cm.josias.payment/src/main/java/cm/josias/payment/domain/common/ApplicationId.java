package cm.josias.payment.domain.common;

import java.util.regex.Pattern;

/** Validated technical identifier of an authenticated client application. */
public record ApplicationId(String value) {

  private static final int MAX_LENGTH = 100;
  private static final Pattern ALLOWED_PATTERN = Pattern.compile("^[A-Za-z0-9._:-]+$");

  public ApplicationId {
    if (value == null || value.isBlank()) {
      throw new InvalidDomainValueException("applicationId must not be blank");
    }
    String trimmed = value.trim();
    if (trimmed.length() > MAX_LENGTH) {
      throw new InvalidDomainValueException(
          "applicationId must not exceed " + MAX_LENGTH + " characters");
    }
    if (!ALLOWED_PATTERN.matcher(trimmed).matches()) {
      throw new InvalidDomainValueException(
          "applicationId contains invalid characters (allowed: A-Z, a-z, 0-9, ., _, :, -)");
    }
    value = trimmed;
  }

  public static ApplicationId of(String value) {
    return new ApplicationId(value);
  }
}
