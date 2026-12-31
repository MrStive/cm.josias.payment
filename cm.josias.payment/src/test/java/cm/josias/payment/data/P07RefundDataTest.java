package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundExecutionMode;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.refund.RefundNotFoundException;
import cm.josias.payment.domain.refund.RefundStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class P07RefundDataTest extends AbstractPostgresDataTest {

  private static final ApplicationId ALPHA = ApplicationId.of("APP-ALPHA");
  private static final ApplicationId BETA = ApplicationId.of("APP-BETA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Autowired private RefundRepository refundRepository;

  @Test
  void shouldPersistIsolateSumReservedAndTrackConfirmedRefunds() {
    Instant now = Instant.parse("2026-12-31T13:00:00Z");
    UUID originalId = UUID.randomUUID();

    Refund r1 =
        Refund.initiateElectronic(
            RefundId.of(UUID.randomUUID()),
            ALPHA,
            originalId,
            "RFD-DATA-1",
            PaymentMethod.ORANGE_MONEY,
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            Money.positive(new BigDecimal("30000"), XAF),
            Money.nonNegative(new BigDecimal("100000"), XAF),
            "partial 1",
            "ADMIN-1",
            now);
    refundRepository.insert(r1);
    assertThat(
            refundRepository.existsConfirmedForOriginalPayment(
                ALPHA, PaymentEntityType.PAYMENT_TRANSACTION, originalId))
        .isFalse();
    assertThatThrownBy(() -> refundRepository.loadForApplication(r1.getId(), BETA))
        .isInstanceOf(RefundNotFoundException.class);

    Refund loaded = refundRepository.loadForApplication(r1.getId(), ALPHA);
    loaded.markSucceeded("FLW-R-1", now.plusSeconds(10));
    refundRepository.update(loaded);

    assertThat(
            refundRepository.existsConfirmedForOriginalPayment(
                ALPHA, PaymentEntityType.PAYMENT_TRANSACTION, originalId))
        .isTrue();

    Refund r2 =
        Refund.initiateElectronic(
            RefundId.of(UUID.randomUUID()),
            ALPHA,
            originalId,
            "RFD-DATA-2",
            PaymentMethod.ORANGE_MONEY,
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            Money.positive(new BigDecimal("20000"), XAF),
            Money.nonNegative(new BigDecimal("70000"), XAF),
            "failed attempt",
            "ADMIN-1",
            now.plusSeconds(20));
    refundRepository.insert(r2);
    Refund loaded2 = refundRepository.loadForApplication(r2.getId(), ALPHA);
    loaded2.markFailed("FLW-R-2", "DECLINED", "declined", now.plusSeconds(30));
    refundRepository.update(loaded2);

    // Failed refund MUST NOT count toward reserved/confirmed total.
    BigDecimal sum =
        refundRepository.sumReservedOrConfirmedAmount(
            ALPHA, PaymentEntityType.PAYMENT_TRANSACTION, originalId);
    assertThat(sum).isEqualByComparingTo("30000");

    assertThat(
            refundRepository.findAllForApplication(
                ALPHA,
                originalId,
                RefundStatus.SUCCEEDED,
                RefundExecutionMode.ELECTRONIC,
                new PageSpec(0, 10)))
        .hasSize(1);
  }
}
