package cm.josias.payment.domain.common;

import org.jspecify.annotations.Nullable;

/**
 * Opaque external reference preserved verbatim without semantic interpretation or transformation.
 */
public record OpaqueReference(String value) {

  public static final int DEFAULT_MAX_LENGTH = 255;
  public static final int MAX_SUPPORTED_LENGTH = 1000;

  public OpaqueReference {
    validate("reference", value, MAX_SUPPORTED_LENGTH);
  }

  public static OpaqueReference required(String fieldName, String value) {
    return required(fieldName, value, DEFAULT_MAX_LENGTH);
  }

  public static OpaqueReference required(String fieldName, String value, int maxLength) {
    if (maxLength < 1 || maxLength > MAX_SUPPORTED_LENGTH) {
      throw new IllegalArgumentException("maxLength must be between 1 and " + MAX_SUPPORTED_LENGTH);
    }
    validate(fieldName, value, maxLength);
    return new OpaqueReference(value);
  }

  @Nullable
  public static OpaqueReference optional(String fieldName, @Nullable String value, int maxLength) {
    if (value == null || value.isEmpty()) {
      return null;
    }
    return required(fieldName, value, maxLength);
  }

  private static void validate(String fieldName, String value, int maxLength) {
    if (value == null || value.isBlank()) {
      throw new InvalidDomainValueException(fieldName + " must not be blank");
    }
    if (value.length() > maxLength) {
      throw new InvalidDomainValueException(
          fieldName + " must not exceed " + maxLength + " characters");
    }
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      if (ch < 32 && ch != '\t' && ch != '\n' && ch != '\r') {
        throw new InvalidDomainValueException(fieldName + " contains forbidden control characters");
      }
    }
  }
}
