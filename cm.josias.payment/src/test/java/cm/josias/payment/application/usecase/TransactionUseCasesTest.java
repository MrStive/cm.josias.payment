package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderErrorCategory;
import cm.josias.payment.application.outbound.provider.ProviderInitResult;
import cm.josias.payment.application.outbound.provider.ProviderNormalizedError;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.views.PaymentTransactionView;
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
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import cm.josias.payment.domain.transaction.InvalidTransactionStateException;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class TransactionUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-31T11:00:00Z");
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  private PaymentRequestRepository requestRepository;
  private PaymentTransactionRepository transactionRepository;
  private PaymentProviderRepository providerRepository;
  private PaymentProviderGatewayRegistry gatewayRegistry;
  private PaymentProviderGateway gateway;
  private ProviderSecretResolver secretResolver;
  private PaymentStatusHistoryRepository historyRepository;
  private PaymentAuditLogger auditLogger;
  private DomainEventPublisher eventPublisher;
  private ClientApplicationContext clientContext;
  private IdempotencyStore idempotencyStore;
  private ReferenceGenerator referenceGenerator;
  private Clock clock;
  private ObjectMapper objectMapper;
  private AtomicBoolean inTransaction;
  private AtomicInteger txCount;
  private TransactionRunner transactionRunner;

  @BeforeEach
  void setUp() {
    requestRepository = mock(PaymentRequestRepository.class);
    transactionRepository = mock(PaymentTransactionRepository.class);
    providerRepository = mock(PaymentProviderRepository.class);
    gatewayRegistry = mock(PaymentProviderGatewayRegistry.class);
    gateway = mock(PaymentProviderGateway.class);
    secretResolver = mock(ProviderSecretResolver.class);
    historyRepository = mock(PaymentStatusHistoryRepository.class);
    auditLogger = mock(PaymentAuditLogger.class);
    eventPublisher = mock(DomainEventPublisher.class);
    clientContext = mock(ClientApplicationContext.class);
    idempotencyStore = mock(IdempotencyStore.class);
    referenceGenerator = mock(ReferenceGenerator.class);
    clock = Clock.fixed(NOW, ZoneOffset.UTC);
    objectMapper = new ObjectMapper();
    inTransaction = new AtomicBoolean(false);
    txCount = new AtomicInteger(0);
    transactionRunner =
        new TransactionRunner() {
          @Override
          public <T> T executeInTransaction(Supplier<T> action) {
            txCount.incrementAndGet();
            inTransaction.set(true);
            try {
              return action.get();
            } finally {
              inTransaction.set(false);
            }
          }
        };

    given(clientContext.requireCurrentApplicationId()).willReturn(APP);
    given(clientContext.currentAuthenticatedSubject()).willReturn(Optional.of("USER-101"));
    given(idempotencyStore.claimOrLoad(any(), any(), any(), any(), any(), any()))
        .willReturn(new IdempotencyStore.ClaimOutcome.Claimed(UUID.randomUUID()));
    given(referenceGenerator.generateTransactionReference()).willReturn("PAY-TX-001");
    given(gatewayRegistry.isOperational(ProviderCode.of("FLUTTERWAVE"))).willReturn(true);
    given(gatewayRegistry.resolve(ProviderCode.of("FLUTTERWAVE"))).willReturn(gateway);
    given(secretResolver.hasRequiredSecrets(any(), any(), any())).willReturn(true);
    given(providerRepository.findActiveByEnvironment(ProviderEnvironment.SANDBOX))
        .willReturn(List.of(flutterwaveProvider()));
    given(
            providerRepository.findByCodeAndEnvironment(
                ProviderCode.of("FLUTTERWAVE"), ProviderEnvironment.SANDBOX))
        .willReturn(Optional.of(flutterwaveProvider()));
  }

  @Test
  void shouldInitiateInTwoPhasesLeavingTimeoutAsPendingUncertain() {
    PaymentRequest request = openRequest();
    AtomicReference<PaymentTransaction> savedTx = new AtomicReference<>();
    given(requestRepository.loadForApplication(request.getId(), APP)).willReturn(request);
    given(transactionRepository.existsInFlightForRequest(request.getId())).willReturn(false);
    org.mockito.Mockito.doAnswer(
            inv -> {
              savedTx.set(inv.getArgument(0));
              return null;
            })
        .when(transactionRepository)
        .insert(any(PaymentTransaction.class));
    given(transactionRepository.loadForApplication(any(), any())).willAnswer(inv -> savedTx.get());

    AtomicBoolean gatewaySawActiveTx = new AtomicBoolean(true);
    given(gateway.initiatePayment(any(), any()))
        .willAnswer(
            inv -> {
              gatewaySawActiveTx.set(inTransaction.get());
              return new ProviderInitResult(
                  NormalizedTransactionStatus.UNCERTAIN,
                  null,
                  null,
                  null,
                  new ProviderNormalizedError(
                      ProviderErrorCategory.TIMEOUT, "FLW_TIMEOUT", "timed out", true));
            });

    PaymentTransactionView view =
        initiateUseCase()
            .execute(
                new InitiateElectronicPaymentUseCase.Command(
                    "idem-tx-1",
                    request.getId().value(),
                    "ORANGE_MONEY",
                    "FLUTTERWAVE",
                    "payer@example.cm",
                    "237690000000",
                    "John",
                    "CM",
                    null));

    assertThat(gatewaySawActiveTx.get()).isFalse();
    assertThat(txCount.get()).isEqualTo(2);
    assertThat(view.status()).isEqualTo("PENDING");
    assertThat(view.uncertain()).isTrue();
    assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.PROCESSING);
    then(eventPublisher).should(never()).publishPaymentFailed(any());
    then(eventPublisher).should(never()).publishPaymentSucceeded(any());
    then(idempotencyStore).should().markCompleted(any(), any(), any(), any(), any(), any());
  }

  @Test
  void shouldReopenRequestOnSynchronousInitFailure() {
    PaymentRequest request = openRequest();
    AtomicReference<PaymentTransaction> savedTx = new AtomicReference<>();
    given(requestRepository.loadForApplication(request.getId(), APP)).willReturn(request);
    org.mockito.Mockito.doAnswer(
            inv -> {
              savedTx.set(inv.getArgument(0));
              return null;
            })
        .when(transactionRepository)
        .insert(any(PaymentTransaction.class));
    given(transactionRepository.loadForApplication(any(), any())).willAnswer(inv -> savedTx.get());
    given(gateway.initiatePayment(any(), any()))
        .willReturn(
            new ProviderInitResult(
                NormalizedTransactionStatus.FAILED,
                null,
                null,
                null,
                new ProviderNormalizedError(
                    ProviderErrorCategory.REJECTED_BY_PROVIDER, "DECLINED", "rejected", false)));

    PaymentTransactionView view =
        initiateUseCase()
            .execute(
                new InitiateElectronicPaymentUseCase.Command(
                    "idem-tx-fail",
                    request.getId().value(),
                    "CARD",
                    "FLUTTERWAVE",
                    "payer@example.cm",
                    null,
                    "John",
                    "CM",
                    null));

    assertThat(view.status()).isEqualTo("FAILED");
    assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.OPEN);
    then(eventPublisher).should().publishPaymentFailed(any());
  }

  @Test
  void shouldVerifySucceededWithTwoPhaseTxAndRejectAmountMismatch() {
    PaymentRequest request = openRequest();
    request.markProcessing(NOW);
    PaymentTransaction tx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            request.getId(),
            APP,
            "PAY-V-1",
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            request.getAmount(),
            NOW,
            NOW.plusSeconds(900));
    tx.markPending("9876", "FLW-REF-1", null, true, "TIMEOUT", "timed out", NOW.plusSeconds(2));

    given(transactionRepository.loadForApplication(tx.getId(), APP)).willReturn(tx);
    given(requestRepository.loadForApplication(request.getId(), APP)).willReturn(request);

    // Amount mismatch -> stays PENDING, no PaymentSucceeded emitted
    given(gateway.checkTransactionStatus(any(), any()))
        .willReturn(
            new ProviderStatusResult(
                NormalizedTransactionStatus.SUCCEEDED,
                "9876",
                "FLW-REF-1",
                "PAY-V-1",
                Money.positive(new BigDecimal("1000"), XAF),
                Money.positive(new BigDecimal("1000"), XAF),
                null,
                "ok",
                NOW,
                null));
    PaymentTransactionView mismatchView = verifyUseCase().execute(tx.getId().value());
    assertThat(mismatchView.status()).isEqualTo("PENDING");
    then(eventPublisher).should(never()).publishPaymentSucceeded(any());

    // Exact match -> SUCCEEDED + request COMPLETED + PaymentSucceeded
    AtomicBoolean verifySawTx = new AtomicBoolean(true);
    given(gateway.checkTransactionStatus(any(), any()))
        .willAnswer(
            inv -> {
              verifySawTx.set(inTransaction.get());
              return new ProviderStatusResult(
                  NormalizedTransactionStatus.SUCCEEDED,
                  "9876",
                  "FLW-REF-1",
                  "PAY-V-1",
                  request.getAmount(),
                  request.getAmount(),
                  Money.positive(new BigDecimal("500"), XAF),
                  "approved",
                  NOW,
                  null);
            });
    PaymentTransactionView okView = verifyUseCase().execute(tx.getId().value());
    assertThat(verifySawTx.get()).isFalse();
    assertThat(okView.status()).isEqualTo("SUCCEEDED");
    assertThat(okView.providerFeeAmount()).isEqualByComparingTo("500");
    assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.COMPLETED);
    then(eventPublisher).should().publishPaymentSucceeded(any());

    // Receipt returns opaque references verbatim
    var receipt =
        new GetTransactionReceiptUseCase(clientContext, transactionRepository, requestRepository)
            .execute(tx.getId().value());
    assertThat(receipt.externalReference()).isEqualTo("EXT-1");
    assertThat(receipt.status()).isEqualTo("SUCCEEDED");

    // Cancelling SUCCEEDED is rejected
    CancelTransactionUseCase cancelUseCase =
        new CancelTransactionUseCase(
            clientContext,
            transactionRepository,
            requestRepository,
            historyRepository,
            auditLogger,
            eventPublisher,
            new IdempotentOperationExecutor(idempotencyStore, clock, Duration.ofHours(24)),
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, PaymentTransactionView.class));
    assertThatThrownBy(
            () ->
                cancelUseCase.execute(
                    new CancelTransactionUseCase.Command(
                        "idem-cancel-ok", tx.getId().value(), "too late", "USER-1")))
        .isInstanceOf(InvalidTransactionStateException.class);
  }

  private InitiateElectronicPaymentUseCase initiateUseCase() {
    return new InitiateElectronicPaymentUseCase(
        requestRepository,
        transactionRepository,
        providerRepository,
        gatewayRegistry,
        secretResolver,
        historyRepository,
        auditLogger,
        eventPublisher,
        clientContext,
        idempotencyStore,
        referenceGenerator,
        transactionRunner,
        ProviderEnvironment.SANDBOX,
        Duration.ofHours(24),
        Duration.ofMinutes(15),
        Duration.ofMinutes(30),
        Duration.ofMinutes(30),
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, PaymentTransactionView.class));
  }

  private VerifyTransactionStatusUseCase verifyUseCase() {
    return new VerifyTransactionStatusUseCase(
        clientContext,
        transactionRepository,
        requestRepository,
        providerRepository,
        gatewayRegistry,
        historyRepository,
        auditLogger,
        eventPublisher,
        transactionRunner,
        clock);
  }

  private static PaymentRequest openRequest() {
    return PaymentRequest.create(
        PaymentRequestId.of(UUID.randomUUID()),
        APP,
        Money.positive(new BigDecimal("50000"), XAF),
        "USER-101",
        "EXT-1",
        "APP-ALPHA",
        "desc",
        PaymentMethod.ORANGE_MONEY,
        "https://app.example/return",
        FeeBearer.MERCHANT,
        null,
        NOW.plus(Duration.ofHours(24)),
        NOW);
  }

  private static PaymentProvider flutterwaveProvider() {
    return PaymentProvider.create(
        PaymentProviderId.of(UUID.randomUUID()),
        ProviderCode.of("FLUTTERWAVE"),
        "Flutterwave Sandbox",
        ProviderType.AGGREGATOR,
        ProviderEnvironment.SANDBOX,
        true,
        "https://api.flutterwave.com",
        "env:FLUTTERWAVE",
        ProviderAuthMechanism.BEARER_SECRET_KEY,
        Set.of(PaymentMethod.ORANGE_MONEY, PaymentMethod.MTN_MOMO, PaymentMethod.CARD),
        Set.of(XAF),
        true,
        true,
        true,
        new BigDecimal("100"),
        new BigDecimal("2800000"),
        NOW);
  }
}
