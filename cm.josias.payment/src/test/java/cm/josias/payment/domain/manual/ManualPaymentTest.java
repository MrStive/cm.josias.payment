package cm.josias.payment.domain.manual;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ManualPaymentTest {

  private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Test
  void shouldRejectCardMethodForManualPayment() {
    assertThatThrownBy(
            () ->
                ManualPayment.record(
                    ManualPaymentId.of(UUID.randomUUID()),
                    ApplicationId.of("APP-ALPHA"),
                    Money.positive(new BigDecimal("10000"), XAF),
                    PaymentMethod.CARD,
                    "PAYER-1",
                    "EXT-1",
                    "APP-ALPHA",
                    null,
                    "ADMIN-1",
                    NOW,
                    "invalid",
                    false,
                    false,
                    null,
                    NOW))
        .isInstanceOf(InvalidDomainValueException.class);
  }

  @Test
  void shouldSupportValidationRejectionCorrectionAndCancellationRules() {
    var outcome =
        ManualPayment.record(
            ManualPaymentId.of(UUID.randomUUID()),
            ApplicationId.of("APP-ALPHA"),
            Money.positive(new BigDecimal("100000"), XAF),
            PaymentMethod.CASH,
            "PAYER-1",
            "EXT-CASH-1",
            "APP-ALPHA",
            null,
            "ADMIN-1",
            NOW.minusSeconds(60),
            "Cash received",
            true,
            false,
            null,
            NOW);
    ManualPayment mp = outcome.payment();
    assertThat(mp.getStatus()).isEqualTo(ManualPaymentStatus.PENDING_VALIDATION);
    assertThat(outcome.event().status()).isEqualTo(ManualPaymentStatus.PENDING_VALIDATION);

    var validated = mp.validate("VALIDATOR-1", "Verified", NOW.plusSeconds(10));
    assertThat(mp.getStatus()).isEqualTo(ManualPaymentStatus.VALIDATED);
    assertThat(validated.validatedBy()).isEqualTo("VALIDATOR-1");

    assertThatThrownBy(() -> mp.validate("VALIDATOR-2", "Again", NOW.plusSeconds(11)))
        .isInstanceOf(InvalidManualPaymentStateException.class);
    assertThatThrownBy(() -> mp.reject("VALIDATOR-2", "Late", NOW.plusSeconds(11)))
        .isInstanceOf(InvalidManualPaymentStateException.class);

    var corrected =
        mp.correct(
            UUID.randomUUID(),
            "ADMIN-2",
            "Amount typo",
            Money.positive(new BigDecimal("95000"), XAF),
            PaymentMethod.CASH,
            "PAYER-1",
            "EXT-CASH-1",
            null,
            NOW.minusSeconds(60),
            "Corrected cash amount",
            NOW.plusSeconds(20));
    assertThat(mp.getAmount().amount()).isEqualByComparingTo("95000");
    assertThat(corrected.correction().previousValues()).contains("100000");
    assertThat(corrected.correction().newValues()).contains("95000");

    var cancelled = mp.cancel("ADMIN-3", "Recorded in error", NOW.plusSeconds(30));
    assertThat(mp.getStatus()).isEqualTo(ManualPaymentStatus.CANCELLED);
    assertThat(cancelled.cancelledBy()).isEqualTo("ADMIN-3");

    assertThatThrownBy(
            () ->
                mp.correct(
                    UUID.randomUUID(),
                    "ADMIN-3",
                    "Too late",
                    Money.positive(new BigDecimal("1000"), XAF),
                    PaymentMethod.CASH,
                    "PAYER-1",
                    "EXT-CASH-1",
                    null,
                    NOW,
                    null,
                    NOW.plusSeconds(40)))
        .isInstanceOf(InvalidManualPaymentStateException.class);
  }
}
