package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.provider.ProviderType;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationSource;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class ReconciliationUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-31T14:00:00Z");
  private static final ProviderCode FLW = ProviderCode.of("FLUTTERWAVE");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");
  private static final CurrencyCode EUR = CurrencyCode.of("EUR");
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");

  @Test
  void shouldDetectAllDiscrepanciesWithoutMutatingTransactions() {
    PaymentTransaction pendingTx = pendingTx("PAY-PEND", "FLW-PEND", "10000");
    PaymentTransaction mismatchTx = succeededTx("PAY-AMT", "FLW-AMT", "20000");
    PaymentTransaction currencyTx = succeededTx("PAY-CUR", "FLW-CUR", "15000");
    PaymentTransaction missingAtProviderTx = succeededTx("PAY-ONLY-INT", "FLW-ONLY-INT", "30000");

    List<StatementEntry> entries =
        List.of(
            new StatementEntry(
                "FLW-PEND",
                "PAY-PEND",
                Money.nonNegative(new BigDecimal("10000"), XAF),
                NormalizedTransactionStatus.SUCCEEDED),
            new StatementEntry(
                "FLW-AMT",
                "PAY-AMT",
                Money.nonNegative(new BigDecimal("19999"), XAF),
                NormalizedTransactionStatus.SUCCEEDED),
            new StatementEntry(
                "FLW-CUR",
                "PAY-CUR",
                Money.nonNegative(new BigDecimal("15000"), EUR),
                NormalizedTransactionStatus.SUCCEEDED),
            new StatementEntry(
                "FLW-GHOST-OK",
                "PAY-GHOST-OK",
                Money.nonNegative(new BigDecimal("5000"), XAF),
                NormalizedTransactionStatus.SUCCEEDED),
            new StatementEntry(
                "FLW-UNKNOWN",
                "PAY-UNKNOWN",
                Money.nonNegative(new BigDecimal("1000"), XAF),
                NormalizedTransactionStatus.FAILED),
            new StatementEntry(
                "FLW-AMT",
                "PAY-AMT",
                Money.nonNegative(new BigDecimal("20000"), XAF),
                NormalizedTransactionStatus.SUCCEEDED));

    List<ReconciliationAnomaly> anomalies =
        ReconciliationEngine.reconcile(
            FLW,
            ProviderEnvironment.SANDBOX,
            ReconciliationSource.STATEMENT_IMPORT,
            List.of(pendingTx, mismatchTx, currencyTx, missingAtProviderTx),
            entries,
            NOW);

    assertThat(anomalies)
        .extracting(ReconciliationAnomaly::getAnomalyType)
        .contains(
            AnomalyType.PENDING_IN_PAYMENT_SUCCEEDED_AT_PROVIDER,
            AnomalyType.AMOUNT_MISMATCH,
            AnomalyType.CURRENCY_MISMATCH,
            AnomalyType.MISSING_IN_PAYMENT,
            AnomalyType.UNKNOWN_REFERENCE,
            AnomalyType.DUPLICATE_PROVIDER_RECORD,
            AnomalyType.MISSING_AT_PROVIDER);
    // Zero automatic financial mutations!
    assertThat(pendingTx.getStatus()).isEqualTo(TransactionStatus.PENDING);
  }

  @Test
  void shouldImportCsvStatementAndPersistAnomalies() {
    PaymentTransactionRepository txRepo = mock(PaymentTransactionRepository.class);
    ReconciliationAnomalyRepository anomalyRepo = mock(ReconciliationAnomalyRepository.class);
    PaymentProviderRepository providerRepo = mock(PaymentProviderRepository.class);
    PaymentProviderGatewayRegistry registry = mock(PaymentProviderGatewayRegistry.class);
    PaymentAuditLogger auditLogger = mock(PaymentAuditLogger.class);
    List<ReconciliationAnomaly> persisted = new ArrayList<>();
    org.mockito.Mockito.doAnswer(
            inv -> {
              persisted.add(inv.getArgument(0));
              return null;
            })
        .when(anomalyRepo)
        .insert(any());
    given(txRepo.findByProviderAndInitiatedBetween(any(), any(), any())).willReturn(List.of());

    var useCase =
        new ReconcileProviderTransactionsUseCase(
            providerRepo,
            txRepo,
            anomalyRepo,
            registry,
            auditLogger,
            directRunner(),
            ProviderEnvironment.SANDBOX,
            Clock.fixed(NOW, ZoneOffset.UTC));

    String csv =
        """
        provider_transaction_id,internal_reference,amount,currency,status
        FLW-CSV-1,PAY-CSV-1,12000,XAF,successful
        FLW-CSV-2,PAY-CSV-2,5000,XAF,failed
        """;
    var summary =
        useCase.runFromStatementImport(
            new ReconcileProviderTransactionsUseCase.ImportCommand(
                "FLUTTERWAVE", "2026-12-30", "2026-12-31", null, csv));

    assertThat(summary.anomaliesDetected()).isEqualTo(2);
    assertThat(persisted)
        .extracting(ReconciliationAnomaly::getAnomalyType)
        .containsExactly(AnomalyType.MISSING_IN_PAYMENT, AnomalyType.UNKNOWN_REFERENCE);
  }

  @Test
  void shouldVerifyPendingBatchAndRecordAnomalyOnAmountMismatch() {
    PaymentRequest req =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            Money.positive(new BigDecimal("10000"), XAF),
            "PAYER-1",
            "EXT-1",
            "APP-ALPHA",
            null,
            PaymentMethod.ORANGE_MONEY,
            null,
            FeeBearer.MERCHANT,
            null,
            NOW.plusSeconds(3600),
            NOW);
    req.markProcessing(NOW);
    PaymentTransaction okTx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            req.getId(),
            APP,
            "PAY-OK",
            FLW,
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            req.getAmount(),
            NOW,
            NOW.plusSeconds(900));
    okTx.markPending("FLW-OK", "R1", null, false, null, null, NOW);
    PaymentTransaction misTx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            req.getId(),
            APP,
            "PAY-MIS",
            FLW,
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            req.getAmount(),
            NOW,
            NOW.plusSeconds(900));
    misTx.markPending("FLW-MIS", "R2", null, false, null, null, NOW);

    PaymentTransactionRepository txRepo = mock(PaymentTransactionRepository.class);
    PaymentRequestRepository reqRepo = mock(PaymentRequestRepository.class);
    PaymentProviderRepository providerRepo = mock(PaymentProviderRepository.class);
    ReconciliationAnomalyRepository anomalyRepo = mock(ReconciliationAnomalyRepository.class);
    PaymentProviderGatewayRegistry registry = mock(PaymentProviderGatewayRegistry.class);
    PaymentProviderGateway gateway = mock(PaymentProviderGateway.class);
    PaymentStatusHistoryRepository histRepo = mock(PaymentStatusHistoryRepository.class);
    PaymentAuditLogger auditLogger = mock(PaymentAuditLogger.class);
    DomainEventPublisher eventPublisher = mock(DomainEventPublisher.class);

    given(txRepo.findPendingTransactions(10)).willReturn(List.of(okTx, misTx));
    given(txRepo.loadForApplication(okTx.getId(), APP)).willReturn(okTx);
    given(txRepo.loadForApplication(misTx.getId(), APP)).willReturn(misTx);
    given(reqRepo.loadForApplication(req.getId(), APP)).willReturn(req);
    given(providerRepo.findByCodeAndEnvironment(FLW, ProviderEnvironment.SANDBOX))
        .willReturn(Optional.of(sandboxFlutterwave()));
    given(registry.resolve(FLW)).willReturn(gateway);
    given(gateway.checkTransactionStatus(any(), any()))
        .willReturn(
            new ProviderStatusResult(
                NormalizedTransactionStatus.SUCCEEDED,
                "FLW-OK",
                "R1",
                "PAY-OK",
                Money.nonNegative(new BigDecimal("10000"), XAF),
                Money.nonNegative(new BigDecimal("10000"), XAF),
                null,
                "approved",
                NOW,
                null))
        .willReturn(
            new ProviderStatusResult(
                NormalizedTransactionStatus.SUCCEEDED,
                "FLW-MIS",
                "R2",
                "PAY-MIS",
                Money.nonNegative(new BigDecimal("9999"), XAF),
                Money.nonNegative(new BigDecimal("9999"), XAF),
                null,
                "approved",
                NOW,
                null));

    var useCase =
        new VerifyPendingTransactionsBatchUseCase(
            txRepo,
            reqRepo,
            providerRepo,
            anomalyRepo,
            registry,
            histRepo,
            auditLogger,
            eventPublisher,
            directRunner(),
            Clock.fixed(NOW, ZoneOffset.UTC));

    var summary = useCase.execute(10);
    assertThat(summary.checkedCount()).isEqualTo(2);
    assertThat(summary.succeededCount()).isEqualTo(1);
    assertThat(summary.anomaliesDetected()).isEqualTo(1);
    assertThat(okTx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
    assertThat(misTx.getStatus()).isEqualTo(TransactionStatus.PENDING);
    then(anomalyRepo).should().insert(any());
    then(eventPublisher).should().publishPaymentSucceeded(any());
    then(eventPublisher).should(never()).publishPaymentFailed(any());
  }

  private static TransactionRunner directRunner() {
    return new TransactionRunner() {
      @Override
      public <T> T executeInTransaction(Supplier<T> action) {
        return action.get();
      }
    };
  }

  private static PaymentTransaction pendingTx(String ref, String provId, String amount) {
    PaymentTransaction tx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            ref,
            FLW,
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            Money.positive(new BigDecimal(amount), XAF),
            NOW,
            NOW.plusSeconds(900));
    tx.markPending(provId, "R-" + ref, null, false, null, null, NOW);
    return tx;
  }

  private static PaymentTransaction succeededTx(String ref, String provId, String amount) {
    PaymentTransaction tx = pendingTx(ref, provId, amount);
    tx.markSucceeded(provId, "R-" + ref, null, "EXT-" + ref, "PAYER-1", null, NOW);
    return tx;
  }

  private static PaymentProvider sandboxFlutterwave() {
    return PaymentProvider.create(
        PaymentProviderId.of(UUID.randomUUID()),
        FLW,
        "Flutterwave Sandbox",
        ProviderType.AGGREGATOR,
        ProviderEnvironment.SANDBOX,
        true,
        "https://api.flutterwave.com",
        "env:FLUTTERWAVE",
        ProviderAuthMechanism.BEARER_SECRET_KEY,
        Set.of(PaymentMethod.ORANGE_MONEY),
        Set.of(XAF),
        true,
        true,
        true,
        null,
        null,
        NOW);
  }
}
