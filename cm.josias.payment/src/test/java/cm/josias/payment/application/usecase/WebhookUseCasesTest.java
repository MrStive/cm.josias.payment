package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderErrorCategory;
import cm.josias.payment.application.outbound.provider.ProviderNormalizedError;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.notification.NotificationStatus;
import cm.josias.payment.domain.notification.PaymentNotification;
import cm.josias.payment.domain.notification.PaymentNotificationId;
import cm.josias.payment.domain.notification.UnauthenticatedWebhookException;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.provider.ProviderType;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.math.BigDecimal;
import java.time.Clock;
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

class WebhookUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");
  private static final ProviderCode FLW = ProviderCode.of("FLUTTERWAVE");

  private Map<PaymentNotificationId, PaymentNotification> storedNotifications;
  private PaymentNotificationRepository notificationRepository;
  private PaymentTransactionRepository transactionRepository;
  private PaymentRequestRepository requestRepository;
  private PaymentProviderRepository providerRepository;
  private PaymentProviderGatewayRegistry gatewayRegistry;
  private PaymentProviderGateway gateway;
  private PaymentStatusHistoryRepository historyRepository;
  private PaymentAuditLogger auditLogger;
  private DomainEventPublisher eventPublisher;
  private AtomicBoolean inTransaction;
  private ReceiveProviderWebhookUseCase receiveUseCase;
  private ReplayPaymentNotificationUseCase replayUseCase;

  @BeforeEach
  void setUp() {
    storedNotifications = new HashMap<>();
    notificationRepository = mock(PaymentNotificationRepository.class);
    org.mockito.Mockito.doAnswer(
            inv -> {
              PaymentNotification n = inv.getArgument(0);
              storedNotifications.put(n.getId(), n);
              return null;
            })
        .when(notificationRepository)
        .insert(any());
    org.mockito.Mockito.doAnswer(
            inv -> {
              PaymentNotification n = inv.getArgument(0);
              storedNotifications.put(n.getId(), n);
              return null;
            })
        .when(notificationRepository)
        .update(any());
    given(notificationRepository.load(any()))
        .willAnswer(inv -> storedNotifications.get(inv.getArgument(0)));

    transactionRepository = mock(PaymentTransactionRepository.class);
    requestRepository = mock(PaymentRequestRepository.class);
    providerRepository = mock(PaymentProviderRepository.class);
    gatewayRegistry = mock(PaymentProviderGatewayRegistry.class);
    gateway = mock(PaymentProviderGateway.class);
    historyRepository = mock(PaymentStatusHistoryRepository.class);
    auditLogger = mock(PaymentAuditLogger.class);
    eventPublisher = mock(DomainEventPublisher.class);
    inTransaction = new AtomicBoolean(false);
    TransactionRunner runner =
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
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    given(providerRepository.findByCodeAndEnvironment(FLW, ProviderEnvironment.SANDBOX))
        .willReturn(Optional.of(sandboxFlutterwave()));
    given(gatewayRegistry.resolve(FLW)).willReturn(gateway);

    receiveUseCase =
        new ReceiveProviderWebhookUseCase(
            notificationRepository,
            transactionRepository,
            requestRepository,
            providerRepository,
            gatewayRegistry,
            historyRepository,
            auditLogger,
            eventPublisher,
            runner,
            ProviderEnvironment.SANDBOX,
            clock);
    replayUseCase =
        new ReplayPaymentNotificationUseCase(
            notificationRepository,
            transactionRepository,
            requestRepository,
            providerRepository,
            gatewayRegistry,
            historyRepository,
            auditLogger,
            eventPublisher,
            runner,
            clock);
  }

  @Test
  void shouldVerifyServerSideOutsideTxAndMarkSucceededWithNotificationReference() {
    PaymentRequest req = openProcessingRequest("10000");
    PaymentTransaction tx = pendingTransaction(req);
    given(transactionRepository.findByProviderOrInternalReference(FLW, "FLW-123", "PAY-1"))
        .willReturn(Optional.of(tx));
    given(transactionRepository.loadForApplication(tx.getId(), APP)).willReturn(tx);
    given(requestRepository.loadForApplication(req.getId(), APP)).willReturn(req);
    given(gateway.verifyAndParseNotification(any(), any()))
        .willAnswer(
            inv -> {
              assertThat(inTransaction.get()).isFalse();
              return new VerifiedProviderNotification(
                  true,
                  "charge.completed",
                  "evt-100",
                  "FLW-123",
                  "FLW-REF-1",
                  "PAY-1",
                  NormalizedTransactionStatus.SUCCEEDED,
                  Money.nonNegative(new BigDecimal("10000"), XAF),
                  null);
            });
    given(gateway.checkTransactionStatus(any(), any()))
        .willAnswer(
            inv -> {
              assertThat(inTransaction.get()).isFalse();
              return new ProviderStatusResult(
                  NormalizedTransactionStatus.SUCCEEDED,
                  "FLW-123",
                  "FLW-REF-1",
                  "PAY-1",
                  Money.nonNegative(new BigDecimal("10000"), XAF),
                  Money.nonNegative(new BigDecimal("10000"), XAF),
                  Money.nonNegative(new BigDecimal("150"), XAF),
                  "approved",
                  NOW,
                  null);
            });

    var ack =
        receiveUseCase.execute(
            "flutterwave", Map.of("verif-hash", "secret"), "{\"event\":\"charge.completed\"}");

    assertThat(ack.status()).isEqualTo("PROCESSED");
    assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
    then(eventPublisher).should().publishPaymentSucceeded(any());
    then(historyRepository)
        .should(org.mockito.Mockito.times(2))
        .append(
            argThat(
                change ->
                    "PROVIDER_WEBHOOK".equals(change.source())
                        && ack.notificationId().toString().equals(change.notificationReference())));
  }

  @Test
  void shouldRejectUnauthenticatedWebhookWithoutTouchingTransaction() {
    given(gateway.verifyAndParseNotification(any(), any()))
        .willReturn(VerifiedProviderNotification.unauthenticated("bad verif-hash"));

    assertThatThrownBy(() -> receiveUseCase.execute("FLUTTERWAVE", Map.of(), "{}"))
        .isInstanceOf(UnauthenticatedWebhookException.class);

    PaymentNotification stored = storedNotifications.values().iterator().next();
    assertThat(stored.getStatus()).isEqualTo(NotificationStatus.REJECTED_UNAUTHENTICATED);
    assertThat(stored.isAuthenticated()).isFalse();
    then(gateway).should(never()).checkTransactionStatus(any(), any());
    then(eventPublisher).shouldHaveNoInteractions();
  }

  @Test
  void shouldIgnoreDuplicateEventIdWithoutDoublePublishing() {
    given(notificationRepository.existsActiveOrProcessedEvent(any(), any(), any()))
        .willReturn(true);
    given(gateway.verifyAndParseNotification(any(), any()))
        .willReturn(
            new VerifiedProviderNotification(
                true,
                "charge.completed",
                "evt-dup",
                "FLW-123",
                "FLW-REF-1",
                "PAY-1",
                NormalizedTransactionStatus.SUCCEEDED,
                Money.nonNegative(new BigDecimal("10000"), XAF),
                null));

    var ack = receiveUseCase.execute("FLUTTERWAVE", Map.of("verif-hash", "ok"), "{}");

    assertThat(ack.status()).isEqualTo("DUPLICATE");
    then(gateway).should(never()).checkTransactionStatus(any(), any());
    then(eventPublisher).shouldHaveNoInteractions();
  }

  @Test
  void shouldQuarantineUnknownReferenceAndAmountMismatchAndLateConflictingFailure() {
    PaymentRequest req = openProcessingRequest("10000");
    PaymentTransaction tx = pendingTransaction(req);

    // 1. Unknown reference
    given(transactionRepository.findByProviderOrInternalReference(FLW, "UNKNOWN", "PAY-X"))
        .willReturn(Optional.empty());
    given(gateway.verifyAndParseNotification(any(), any()))
        .willReturn(
            new VerifiedProviderNotification(
                true,
                "charge.completed",
                "evt-u",
                "UNKNOWN",
                "R",
                "PAY-X",
                NormalizedTransactionStatus.SUCCEEDED,
                null,
                null));
    assertThat(receiveUseCase.execute("FLUTTERWAVE", Map.of(), "{}").status())
        .isEqualTo("QUARANTINED");

    // 2. Reported amount mismatch
    given(transactionRepository.findByProviderOrInternalReference(FLW, "FLW-123", "PAY-1"))
        .willReturn(Optional.of(tx));
    given(gateway.verifyAndParseNotification(any(), any()))
        .willReturn(
            new VerifiedProviderNotification(
                true,
                "charge.completed",
                "evt-m",
                "FLW-123",
                "R",
                "PAY-1",
                NormalizedTransactionStatus.SUCCEEDED,
                Money.nonNegative(new BigDecimal("500"), XAF),
                null));
    assertThat(receiveUseCase.execute("FLUTTERWAVE", Map.of(), "{}").status())
        .isEqualTo("QUARANTINED");

    // 3. Conflicting late FAILED notification on SUCCEEDED transaction
    tx.markSucceeded("FLW-123", "R", null, "EXT-1", "PAYER-1", null, NOW);
    given(gateway.verifyAndParseNotification(any(), any()))
        .willReturn(
            new VerifiedProviderNotification(
                true,
                "charge.completed",
                "evt-late",
                "FLW-123",
                "R",
                "PAY-1",
                NormalizedTransactionStatus.FAILED,
                Money.nonNegative(new BigDecimal("10000"), XAF),
                null));
    assertThat(receiveUseCase.execute("FLUTTERWAVE", Map.of(), "{}").status())
        .isEqualTo("QUARANTINED");
    assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
    then(eventPublisher).shouldHaveNoInteractions();
  }

  @Test
  void shouldPersistFailedOnUncertainVerifyAndSucceedOnReplay() {
    PaymentRequest req = openProcessingRequest("10000");
    PaymentTransaction tx = pendingTransaction(req);
    given(transactionRepository.findByProviderOrInternalReference(FLW, "FLW-123", "PAY-1"))
        .willReturn(Optional.of(tx));
    given(transactionRepository.loadForApplication(tx.getId(), APP)).willReturn(tx);
    given(transactionRepository.findForApplication(tx.getId(), APP)).willReturn(Optional.of(tx));
    given(requestRepository.loadForApplication(req.getId(), APP)).willReturn(req);
    given(gateway.verifyAndParseNotification(any(), any()))
        .willReturn(
            new VerifiedProviderNotification(
                true,
                "charge.completed",
                "evt-retry",
                "FLW-123",
                "FLW-REF-1",
                "PAY-1",
                NormalizedTransactionStatus.SUCCEEDED,
                Money.nonNegative(new BigDecimal("10000"), XAF),
                null));
    given(gateway.checkTransactionStatus(any(), any()))
        .willReturn(
            new ProviderStatusResult(
                NormalizedTransactionStatus.UNCERTAIN,
                "FLW-123",
                null,
                "PAY-1",
                null,
                null,
                null,
                null,
                NOW,
                new ProviderNormalizedError(
                    ProviderErrorCategory.TIMEOUT, "FLW_TIMEOUT", "timeout", true)))
        .willReturn(
            new ProviderStatusResult(
                NormalizedTransactionStatus.SUCCEEDED,
                "FLW-123",
                "FLW-REF-1",
                "PAY-1",
                Money.nonNegative(new BigDecimal("10000"), XAF),
                Money.nonNegative(new BigDecimal("10000"), XAF),
                null,
                "approved",
                NOW,
                null));

    var ack = receiveUseCase.execute("FLUTTERWAVE", Map.of(), "{}");
    assertThat(ack.status()).isEqualTo("FAILED");
    assertThat(tx.getStatus()).isEqualTo(TransactionStatus.PENDING);

    var replayed = replayUseCase.execute(ack.notificationId());
    assertThat(replayed.status()).isEqualTo("PROCESSED");
    assertThat(tx.getStatus()).isEqualTo(TransactionStatus.SUCCEEDED);
    then(eventPublisher).should().publishPaymentSucceeded(any());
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

  private static PaymentRequest openProcessingRequest(String amount) {
    PaymentRequest req =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            Money.positive(new BigDecimal(amount), XAF),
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
    return req;
  }

  private static PaymentTransaction pendingTransaction(PaymentRequest req) {
    PaymentTransaction tx =
        PaymentTransaction.initiate(
            PaymentTransactionId.of(UUID.randomUUID()),
            req.getId(),
            APP,
            "PAY-1",
            FLW,
            ProviderEnvironment.SANDBOX,
            PaymentMethod.ORANGE_MONEY,
            req.getAmount(),
            NOW,
            NOW.plusSeconds(900));
    tx.markPending("FLW-123", "FLW-REF-1", null, false, null, null, NOW);
    return tx;
  }
}
