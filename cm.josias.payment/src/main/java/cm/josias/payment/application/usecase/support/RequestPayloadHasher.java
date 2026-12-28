package cm.josias.payment.application.usecase.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.jspecify.annotations.Nullable;

/**
 * Computes deterministic, collision-resistant SHA-256 hashes over length-prefixed canonical request
 * fields to detect idempotency key reuse with altered payloads.
 */
public final class RequestPayloadHasher {

  private RequestPayloadHasher() {}

  public static String sha256Of(@Nullable String... fields) {
    StringBuilder canonical = new StringBuilder();
    if (fields != null) {
      for (String field : fields) {
        if (field == null) {
          canonical.append("N;");
        } else {
          canonical.append('S').append(field.length()).append(':').append(field).append(';');
        }
      }
    }
    return sha256Hex(canonical.toString());
  }

  public static String sha256Hex(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hashed);
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 MessageDigest algorithm is unavailable", exception);
    }
  }
}
