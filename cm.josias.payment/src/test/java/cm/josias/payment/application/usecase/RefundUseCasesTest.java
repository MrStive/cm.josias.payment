package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderRefundResult;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.application.views.RefundView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.manual.InvalidManualPaymentStateException;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.provider.ProviderType;
import cm.josias.payment.domain.refund.ExcessiveRefundAmountException;
import cm.josias.payment.domain.refund.Refund;
import cm.josias.payment.domain.refund.RefundId;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class RefundUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-31T13:00:00Z");
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");
  private static final ProviderCode FLW = ProviderCode.of("FLUTTERWAVE");

  private ClientApplicationContext clientContext;
  private PaymentTransactionRepository transactionRepository;
  private ManualPaymentRepository manualPaymentRepository;
  private PaymentProviderRepository providerRepository;
  private RefundRepository refundRepository;
  private PaymentEvidenceRepository evidenceRepository;
  private PaymentProviderGatewayRegistry gatewayRegistry;
  private PaymentProviderGateway gateway;
  private PaymentStatusHistoryRepository historyRepository;
  private PaymentAuditLogger auditLogger;
  private DomainEventPublisher eventPublisher;
  private IdempotencyStore idempotencyStore;
  private ReferenceGenerator referenceGenerator;
  private ObjectMapper objectMapper;
  private Clock clock;
  private IdempotentOperationExecutor idempotentExecutor;
  private AtomicBoolean inTransaction;
  private TransactionRunner transactionRunner;
  private Map<RefundId, Refund> storedRefunds;

  @BeforeEach
  void setUp() {
    storedRefunds = new HashMap<>();
    clientContext = mock(ClientApplicationContext.class);
    transactionRepository = mock(PaymentTransactionRepository.class);
    manualPaymentRepository = mock(ManualPaymentRepository.class);
    providerRepository = mock(PaymentProviderRepository.class);
    refundRepository = mock(RefundRepository.class);
    evidenceRepository = mock(PaymentEvidenceRepository.class);
    gatewayRegistry = mock(PaymentProviderGatewayRegistry.class);
    gateway = mock(PaymentProviderGateway.class);
    historyRepository = mock(PaymentStatusHistoryRepository.class);
    auditLogger = mock(PaymentAuditLogger.class);
    eventPublisher = mock(DomainEventPublisher.class);
    idempotencyStore = mock(IdempotencyStore.class);
    referenceGenerator = mock(ReferenceGenerator.class);
    objectMapper = new ObjectMapper();
    clock = Clock.fixed(NOW, ZoneOffset.UTC);
    idempotentExecutor =
        new IdempotentOperationExecutor(idempotencyStore, clock, Duration.ofHours(24));
    inTransaction = new AtomicBoolean(false);
    transactionRunner =
        new TransactionRunner() {
          @Override
          public <T> T executeInTransaction(Supplier<T> action) {
            inTransaction.set(true);
            try {
              return action.get();
            } finally {
              inTransaction.set(false);
            }
          }
        };

    given(clientContext.requireCurrentApplicationId()).willReturn(APP);
    given(clientContext.currentAuthenticatedSubject()).willReturn(Optional.of("ADMIN-1"));
    given(idempotencyStore.claimOrLoad(any(), any(), any(), any(), any(), any()))
        .willReturn(new IdempotencyStore.ClaimOutcome.Claimed(UUID.randomUUID()));
    given(referenceGenerator.generateTransactionReference())
        .willReturn(UUID.randomUUID().toString());
    org.mockito.Mockito.doAnswer(
            inv -> {
              Refund r = inv.getArgument(0);
              storedRefunds.put(r.getId(), r);
              return null;
            })
        .when(refundRepository)
        .insert(any());
    given(refundRepository.update(any()))
        .willAnswer(
            inv -> {
              Refund r = inv.getArgument(0);
              storedRefunds.put(r.getId(), r);
              return r;
            });
    given(refundRepository.loadForApplication(any(), any()))
        .willAnswer(inv -> storedRefunds.get(inv.getArgument(0)));
  }

  @Test
  void shouldInitiateElectronicRefundOutsideTxAndRejectExcessiveAmount() {
    PaymentTransaction tx = succeededTransaction("100000");
    given(transactionRepository.loadForApplication(tx.getId(), APP)).willReturn(tx);
    given(providerRepository.findByCodeAndEnvironment(FLW, ProviderEnvironment.SANDBOX))
        .willReturn(Optional.of(sandboxFlutterwave()));
    given(gatewayRegistry.resolve(FLW)).willReturn(gateway);
    given(
            refundRepository.sumReservedOrConfirmedAmount(
                APP, PaymentEntityType.PAYMENT_TRANSACTION, tx.getId().value()))
        .willReturn(new BigDecimal("30000"));
    given(gateway.initiateRefund(any(), any()))
        .willAnswer(
            inv -> {
              assertThat(inTransaction.get()).isFalse();
              return new ProviderRefundResult(NormalizedTransactionStatus.PENDING, "FLW-R-1", null);
            });

    var useCase =
        new InitiateElectronicRefundUseCase(
            clientContext,
            transactionRepository,
            providerRepository,
            refundRepository,
            gatewayRegistry,
            historyRepository,
            auditLogger,
            eventPublisher,
            idempotencyStore,
            referenceGenerator,
            transactionRunner,
            Duration.ofHours(24),
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, RefundView.class));

    RefundView view =
        useCase.execute(
            new InitiateElectronicRefundUseCase.Command(
                "idem-rfd-1",
                tx.getId().value(),
                new BigDecimal("70000"),
                "XAF",
                "partial refund",
                "ADMIN-1"));
    assertThat(view.status()).isEqualTo("PENDING");
    assertThat(view.providerRefundId()).isEqualTo("FLW-R-1");

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new InitiateElectronicRefundUseCase.Command(
                        "idem-rfd-2",
                        tx.getId().value(),
                        new BigDecimal("70001"),
                        "XAF",
                        "excessive",
                        "ADMIN-1")))
        .isInstanceOf(ExcessiveRefundAmountException.class);
  }

  @Test
  void shouldEnforceManualEvidenceConfigAndBlockCancelOfRefundedManualPayment() {
    ManualPayment mp =
        ManualPayment.record(
                ManualPaymentId.of(UUID.randomUUID()),
                APP,
                Money.positive(new BigDecimal("50000"), XAF),
                PaymentMethod.CASH,
                "PAYER-1",
                "EXT-MP-1",
                "APP-ALPHA",
                null,
                "ADMIN-1",
                NOW,
                null,
                false,
                false,
                null,
                NOW)
            .payment();
    given(manualPaymentRepository.loadForApplication(mp.getId(), APP)).willReturn(mp);
    given(
            refundRepository.sumReservedOrConfirmedAmount(
                APP, PaymentEntityType.MANUAL_PAYMENT, mp.getId().value()))
        .willReturn(BigDecimal.ZERO);

    var requiringEvidence =
        new RecordManualRefundUseCase(
            clientContext,
            transactionRepository,
            manualPaymentRepository,
            refundRepository,
            evidenceRepository,
            historyRepository,
            auditLogger,
            eventPublisher,
            idempotentExecutor,
            referenceGenerator,
            true,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, RefundView.class));

    assertThatThrownBy(
            () ->
                requiringEvidence.execute(
                    new RecordManualRefundUseCase.Command(
                        "idem-mr-1",
                        "MANUAL_PAYMENT",
                        mp.getId().value(),
                        new BigDecimal("10000"),
                        "XAF",
                        "CASH",
                        "cash return",
                        "ADMIN-1",
                        true,
                        null)))
        .isInstanceOf(InvalidDomainValueException.class);

    RefundView created =
        requiringEvidence.execute(
            new RecordManualRefundUseCase.Command(
                "idem-mr-2",
                "MANUAL_PAYMENT",
                mp.getId().value(),
                new BigDecimal("10000"),
                "XAF",
                "CASH",
                "cash return",
                "ADMIN-1",
                true,
                new RecordManualRefundUseCase.EvidenceInput(
                    "s3://proof/rfd.pdf", "application/pdf", "ADMIN-1")));
    assertThat(created.status()).isEqualTo("SUCCEEDED");
    then(evidenceRepository).should().append(any());
    then(eventPublisher).should().publishRefundSucceeded(any());

    given(
            refundRepository.existsConfirmedForOriginalPayment(
                APP, PaymentEntityType.MANUAL_PAYMENT, mp.getId().value()))
        .willReturn(true);
    var cancelManual =
        new CancelManualPaymentUseCase(
            clientContext,
            manualPaymentRepository,
            refundRepository,
            historyRepository,
            auditLogger,
            eventPublisher,
            idempotentExecutor,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, ManualPaymentView.class));

    assertThatThrownBy(
            () ->
                cancelManual.execute(
                    new CancelManualPaymentUseCase.Command(
                        "idem-cmp-1", mp.getId().value(), "ADMIN-1", "attempt cancel")))
        .isInstanceOf(InvalidManualPaymentStateException.class);
  }

  private static PaymentTransaction succeededTransaction(String amount) {
    PaymentTransaction tx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            "PAY-RFD-1",
            FLW,
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            Money.positive(new BigDecimal(amount), XAF),
            NOW,
            NOW.plusSeconds(900));
    tx.markSucceeded("FLW-123", "FLW-REF-1", null, "EXT-1", "PAYER-1", null, NOW);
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
        Set.of(PaymentMethod.ORANGE_MONEY, PaymentMethod.CARD),
        Set.of(XAF),
        true,
        true,
        true,
        null,
        null,
        NOW);
  }
}
