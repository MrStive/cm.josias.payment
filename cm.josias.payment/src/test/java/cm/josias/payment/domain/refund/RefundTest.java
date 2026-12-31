package cm.josias.payment.domain.refund;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RefundTest {

  private static final Instant NOW = Instant.parse("2026-12-31T13:00:00Z");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Test
  void shouldRejectRefundExceedingRemainingBalance() {
    assertThatThrownBy(
            () ->
                Refund.initiateElectronic(
                    RefundId.of(UUID.randomUUID()),
                    ApplicationId.of("APP-ALPHA"),
                    UUID.randomUUID(),
                    "RFD-1",
                    PaymentMethod.ORANGE_MONEY,
                    ProviderCode.of("FLUTTERWAVE"),
                    ProviderEnvironment.SANDBOX,
                    Money.positive(new BigDecimal("70001"), XAF),
                    Money.nonNegative(new BigDecimal("70000"), XAF),
                    "too much",
                    "ADMIN-1",
                    NOW))
        .isInstanceOf(ExcessiveRefundAmountException.class);
  }

  @Test
  void shouldEnforceRefundLifecycleAndForbidSucceededToFailed() {
    Refund refund =
        Refund.initiateElectronic(
            RefundId.of(UUID.randomUUID()),
            ApplicationId.of("APP-ALPHA"),
            UUID.randomUUID(),
            "RFD-2",
            PaymentMethod.CARD,
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            Money.positive(new BigDecimal("30000"), XAF),
            Money.nonNegative(new BigDecimal("100000"), XAF),
            "partial",
            "ADMIN-1",
            NOW);
    assertThat(refund.getStatus()).isEqualTo(RefundStatus.INITIATED);

    refund.markPending("FLW-RFD-1", false, null, null, NOW.plusSeconds(5));
    assertThat(refund.getStatus()).isEqualTo(RefundStatus.PENDING);

    var evt = refund.markSucceeded("FLW-RFD-1", NOW.plusSeconds(20));
    assertThat(refund.getStatus()).isEqualTo(RefundStatus.SUCCEEDED);
    assertThat(evt.amount().amount()).isEqualByComparingTo("30000");

    assertThatThrownBy(
            () -> refund.markFailed("FLW-RFD-1", "ERR", "late fail", NOW.plusSeconds(30)))
        .isInstanceOf(InvalidRefundStateException.class);
  }

  @Test
  void shouldRecordManualExternalRefundConfirmedOrPending() {
    var confirmed =
        Refund.recordManualExternal(
            RefundId.of(UUID.randomUUID()),
            ApplicationId.of("APP-ALPHA"),
            PaymentEntityType.MANUAL_PAYMENT,
            UUID.randomUUID(),
            "RFD-3",
            PaymentMethod.CASH,
            Money.positive(new BigDecimal("25000"), XAF),
            Money.nonNegative(new BigDecimal("50000"), XAF),
            "cash return",
            "ADMIN-1",
            true,
            NOW);
    assertThat(confirmed.refund().getStatus()).isEqualTo(RefundStatus.SUCCEEDED);
    assertThat(confirmed.event()).isNotNull();

    var pending =
        Refund.recordManualExternal(
            RefundId.of(UUID.randomUUID()),
            ApplicationId.of("APP-ALPHA"),
            PaymentEntityType.MANUAL_PAYMENT,
            UUID.randomUUID(),
            "RFD-4",
            PaymentMethod.BANK_TRANSFER,
            Money.positive(new BigDecimal("25000"), XAF),
            Money.nonNegative(new BigDecimal("50000"), XAF),
            "bank return",
            "ADMIN-1",
            false,
            NOW);
    assertThat(pending.refund().getStatus()).isEqualTo(RefundStatus.PENDING);
    assertThat(pending.event()).isNull();
  }
}
