package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.outbound.ManualPaymentCorrectionRepository;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.manual.ManualPaymentNotFoundException;
import cm.josias.payment.domain.manual.ManualPaymentStatus;
import cm.josias.payment.domain.manual.PaymentEvidence;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class P05ManualPaymentDataTest extends AbstractPostgresDataTest {

  private static final ApplicationId ALPHA = ApplicationId.of("APP-ALPHA");
  private static final ApplicationId BETA = ApplicationId.of("APP-BETA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Autowired private ManualPaymentRepository manualPaymentRepository;
  @Autowired private ManualPaymentCorrectionRepository correctionRepository;
  @Autowired private PaymentEvidenceRepository evidenceRepository;

  @Test
  void shouldPersistIsolateDetectDuplicatesCorrectAndAttachEvidence() {
    Instant now = Instant.parse("2026-12-31T12:00:00Z");
    ManualPayment mp =
        ManualPayment.record(
                ManualPaymentId.of(UUID.randomUUID()),
                ALPHA,
                Money.positive(new BigDecimal("100000"), XAF),
                PaymentMethod.CASH,
                "PAYER-1",
                "OP-DATA-1",
                "APP-ALPHA",
                null,
                "ADMIN-1",
                now.minusSeconds(120),
                "Cash",
                true,
                false,
                null,
                now)
            .payment();
    manualPaymentRepository.insert(mp);

    assertThatThrownBy(() -> manualPaymentRepository.loadForApplication(mp.getId(), BETA))
        .isInstanceOf(ManualPaymentNotFoundException.class);

    var dups =
        manualPaymentRepository.findPotentialDuplicates(
            ALPHA, PaymentMethod.CASH, mp.getAmount(), "PAYER-1", "OP-DATA-OTHER");
    assertThat(dups).hasSize(1);

    ManualPayment loaded = manualPaymentRepository.loadForApplication(mp.getId(), ALPHA);
    loaded.validate("CHECKER-1", "ok", now.plusSeconds(10));
    manualPaymentRepository.update(loaded);

    loaded = manualPaymentRepository.loadForApplication(mp.getId(), ALPHA);
    var correctionOutcome =
        loaded.correct(
            UUID.randomUUID(),
            "ADMIN-2",
            "Adjusted amount",
            Money.positive(new BigDecimal("99000"), XAF),
            PaymentMethod.CASH,
            "PAYER-1",
            "OP-DATA-1",
            null,
            now.minusSeconds(120),
            "Adjusted",
            now.plusSeconds(20));
    ManualPayment updated = manualPaymentRepository.update(loaded);
    correctionRepository.append(correctionOutcome.correction());

    assertThat(updated.getStatus()).isEqualTo(ManualPaymentStatus.VALIDATED);
    assertThat(updated.getAmount().amount()).isEqualByComparingTo("99000");

    Long version =
        jdbcTemplate.queryForObject(
            "SELECT c_version FROM t_manual_payment WHERE c_id = ?",
            Long.class,
            mp.getId().value());
    assertThat(version).isGreaterThanOrEqualTo(2L);

    assertThat(correctionRepository.findByManualPayment(ALPHA, mp.getId())).hasSize(1);
    assertThat(correctionRepository.findByManualPayment(BETA, mp.getId())).isEmpty();

    evidenceRepository.append(
        new PaymentEvidence(
            UUID.randomUUID(),
            ALPHA,
            PaymentEntityType.MANUAL_PAYMENT,
            mp.getId().value().toString(),
            "s3://docs/receipt-1.pdf",
            "application/pdf",
            "ADMIN-1",
            now));
    assertThat(
            evidenceRepository.findByEntity(
                ALPHA, PaymentEntityType.MANUAL_PAYMENT, mp.getId().value().toString()))
        .hasSize(1);

    assertThat(
            manualPaymentRepository.findAllForApplication(
                ALPHA, ManualPaymentStatus.VALIDATED, null, null, null, new PageSpec(0, 10)))
        .hasSize(1);
  }
}
