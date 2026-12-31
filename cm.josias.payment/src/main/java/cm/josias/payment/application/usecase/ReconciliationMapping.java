package cm.josias.payment.application.usecase;

import cm.josias.payment.application.views.ReconciliationAnomalyView;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.reconciliation.AnomalyResolutionStatus;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

final class ReconciliationMapping {

  private ReconciliationMapping() {}

  static ReconciliationAnomalyView toView(ReconciliationAnomaly a) {
    return new ReconciliationAnomalyView(
        a.getId().value(),
        a.getProviderCode().value(),
        a.getProviderEnvironment().name(),
        a.getApplicationId() == null ? null : a.getApplicationId().value(),
        a.getTransactionId() == null ? null : a.getTransactionId().value(),
        a.getInternalReference(),
        a.getProviderTransactionId(),
        a.getAnomalyType().name(),
        a.getSource().name(),
        a.getExpectedAmount() == null ? null : a.getExpectedAmount().amount(),
        a.getExpectedAmount() == null ? null : a.getExpectedAmount().currency().value(),
        a.getProviderAmount() == null ? null : a.getProviderAmount().amount(),
        a.getProviderAmount() == null ? null : a.getProviderAmount().currency().value(),
        a.getInternalStatus(),
        a.getProviderStatus(),
        a.getDetails(),
        a.getResolutionStatus().name(),
        a.getResolvedBy() == null ? null : a.getResolvedBy().value(),
        a.getResolutionNotes() == null ? null : a.getResolutionNotes().value(),
        a.getDetectedAt(),
        a.getResolvedAt(),
        a.getUpdatedAt());
  }

  static LocalDate parseLocalDate(String fieldName, String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException(fieldName + " must not be blank");
    }
    try {
      return LocalDate.parse(raw.trim());
    } catch (DateTimeParseException ex) {
      throw new InvalidDomainValueException(fieldName + " must be an ISO-8601 date (YYYY-MM-DD)");
    }
  }

  @Nullable
  static AnomalyType parseOptionalAnomalyType(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return AnomalyType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported anomalyType: " + raw);
    }
  }

  @Nullable
  static AnomalyResolutionStatus parseOptionalResolutionStatus(@Nullable String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      return AnomalyResolutionStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new InvalidDomainValueException("unsupported resolutionStatus: " + raw);
    }
  }
}
