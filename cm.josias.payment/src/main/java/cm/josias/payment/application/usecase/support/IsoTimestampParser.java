package cm.josias.payment.application.usecase.support;

import cm.josias.payment.domain.common.InvalidDomainValueException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

public final class IsoTimestampParser {

  private IsoTimestampParser() {}

  public static Instant parseInstant(String fieldName, String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException(fieldName + " must not be blank");
    }
    String trimmed = raw.trim();
    try {
      return Instant.parse(trimmed);
    } catch (DateTimeParseException ignored) {
      // Try OffsetDateTime next.
    }
    try {
      return OffsetDateTime.parse(trimmed).toInstant();
    } catch (DateTimeParseException ignored) {
      // Try LocalDateTime (interpreted as UTC) next.
    }
    try {
      return LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC);
    } catch (DateTimeParseException ex) {
      throw new InvalidDomainValueException(fieldName + " must be a valid ISO-8601 timestamp");
    }
  }
}
