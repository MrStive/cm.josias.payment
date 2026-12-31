package cm.josias.payment.domain.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReconciliationAnomalyTest {

  private static final Instant NOW = Instant.parse("2026-12-31T14:00:00Z");

  @Test
  void shouldSupportReviewResolveAndRejectChangesAfterFinalState() {
    ReconciliationAnomaly anomaly =
        ReconciliationAnomaly.detect(
            ReconciliationAnomalyId.of(UUID.randomUUID()),
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            null,
            null,
            "PAY-1",
            "FLW-1",
            AnomalyType.MISSING_IN_PAYMENT,
            ReconciliationSource.STATEMENT_IMPORT,
            null,
            null,
            null,
            "SUCCEEDED",
            "absent",
            NOW);
    assertThat(anomaly.getResolutionStatus()).isEqualTo(AnomalyResolutionStatus.OPEN);

    anomaly.markInReview("ADMIN-1", "checking provider dashboard", NOW.plusSeconds(10));
    assertThat(anomaly.getResolutionStatus()).isEqualTo(AnomalyResolutionStatus.IN_REVIEW);

    anomaly.resolve("ADMIN-2", "manual adjustment completed", NOW.plusSeconds(20));
    assertThat(anomaly.getResolutionStatus()).isEqualTo(AnomalyResolutionStatus.RESOLVED);
    assertThat(anomaly.getResolvedAt()).isEqualTo(NOW.plusSeconds(20));

    assertThatThrownBy(() -> anomaly.dismiss("ADMIN-3", "too late", NOW.plusSeconds(30)))
        .isInstanceOf(InvalidAnomalyStateException.class);
  }
}
