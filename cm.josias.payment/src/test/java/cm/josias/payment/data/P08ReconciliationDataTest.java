package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.reconciliation.AnomalyResolutionStatus;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyId;
import cm.josias.payment.domain.reconciliation.ReconciliationSource;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class P08ReconciliationDataTest extends AbstractPostgresDataTest {

  private static final ProviderCode FLW = ProviderCode.of("FLUTTERWAVE");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Autowired private ReconciliationAnomalyRepository anomalyRepository;
  @Autowired private PaymentRequestRepository requestRepository;
  @Autowired private PaymentTransactionRepository transactionRepository;

  @Test
  void shouldPersistUpdateFilterAnomaliesAndQueryPendingAndDateRange() {
    Instant now = Instant.parse("2026-12-31T14:00:00Z");
    ApplicationId alpha = ApplicationId.of("APP-ALPHA");

    PaymentRequest req =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            alpha,
            Money.positive(new BigDecimal("10000"), XAF),
            "PAYER-1",
            "EXT-RECON-1",
            "APP-ALPHA",
            null,
            PaymentMethod.ORANGE_MONEY,
            null,
            FeeBearer.MERCHANT,
            null,
            now.plusSeconds(3600),
            now);
    requestRepository.insert(req);
    PaymentTransaction tx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            req.getId(),
            alpha,
            "PAY-RECON-1",
            FLW,
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            req.getAmount(),
            now,
            now.plusSeconds(900));
    tx.markPending("FLW-RECON-1", "REF-1", null, true, null, null, now);
    transactionRepository.insert(tx);

    assertThat(transactionRepository.findPendingTransactions(10)).hasSize(1);
    assertThat(
            transactionRepository.findByProviderAndInitiatedBetween(
                FLW, now.minusSeconds(60), now.plusSeconds(60)))
        .hasSize(1);

    ReconciliationAnomaly anomaly =
        ReconciliationAnomaly.detect(
            ReconciliationAnomalyId.of(UUID.randomUUID()),
            FLW,
            ProviderEnvironment.SANDBOX,
            alpha,
            tx.getId(),
            "PAY-RECON-1",
            "FLW-RECON-1",
            AnomalyType.AMOUNT_MISMATCH,
            ReconciliationSource.STATEMENT_IMPORT,
            tx.getAmount(),
            Money.nonNegative(new BigDecimal("9500"), XAF),
            "PENDING",
            "SUCCEEDED",
            "amount differs",
            now);
    anomalyRepository.insert(anomaly);

    assertThat(
            anomalyRepository.findAll(
                FLW,
                AnomalyType.AMOUNT_MISMATCH,
                AnomalyResolutionStatus.OPEN,
                new PageSpec(0, 10)))
        .hasSize(1);

    ReconciliationAnomaly loaded = anomalyRepository.load(anomaly.getId());
    loaded.resolve("ADMIN-1", "verified with bank", now.plusSeconds(60));
    anomalyRepository.update(loaded);

    assertThat(
            anomalyRepository.findAll(
                FLW,
                AnomalyType.AMOUNT_MISMATCH,
                AnomalyResolutionStatus.RESOLVED,
                new PageSpec(0, 10)))
        .hasSize(1);
  }
}
