package cm.josias.payment.domain.common;

/** Client-supplied idempotency key scoped to applicationId and operation. */
public record IdempotencyKey(String value) {

  private static final int MAX_LENGTH = 255;

  public IdempotencyKey {
    if (value == null || value.isBlank()) {
      throw new InvalidIdempotencyKeyException("idempotencyKey must not be blank");
    }
    String trimmed = value.trim();
    if (trimmed.length() > MAX_LENGTH) {
      throw new InvalidIdempotencyKeyException(
          "idempotencyKey must not exceed " + MAX_LENGTH + " characters");
    }
    for (int i = 0; i < trimmed.length(); i++) {
      char ch = trimmed.charAt(i);
      if (ch < 32 || ch == 127) {
        throw new InvalidIdempotencyKeyException(
            "idempotencyKey contains forbidden control characters");
      }
    }
    value = trimmed;
  }

  public static IdempotencyKey of(String value) {
    return new IdempotencyKey(value);
  }
}
