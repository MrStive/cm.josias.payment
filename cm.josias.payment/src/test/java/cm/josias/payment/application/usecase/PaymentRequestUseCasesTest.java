package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.InvalidAmountException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.common.UnsupportedCurrencyException;
import cm.josias.payment.domain.request.DuplicatePaymentRequestException;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class PaymentRequestUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");

  private PaymentRequestRepository repository;
  private PaymentStatusHistoryRepository historyRepository;
  private PaymentAuditLogger auditLogger;
  private DomainEventPublisher eventPublisher;
  private ClientApplicationContext clientContext;
  private IdempotencyStore idempotencyStore;
  private IdempotentOperationExecutor idempotentExecutor;
  private Clock clock;
  private ObjectMapper objectMapper;

  @BeforeEach
  void setUp() {
    repository = mock(PaymentRequestRepository.class);
    historyRepository = mock(PaymentStatusHistoryRepository.class);
    auditLogger = mock(PaymentAuditLogger.class);
    eventPublisher = mock(DomainEventPublisher.class);
    clientContext = mock(ClientApplicationContext.class);
    idempotencyStore = mock(IdempotencyStore.class);
    clock = Clock.fixed(NOW, ZoneOffset.UTC);
    objectMapper = new ObjectMapper();
    idempotentExecutor =
        new IdempotentOperationExecutor(idempotencyStore, clock, Duration.ofHours(24));

    given(clientContext.requireCurrentApplicationId()).willReturn(APP);
    given(clientContext.currentAuthenticatedSubject()).willReturn(Optional.of("USER-101"));
    given(
            idempotencyStore.claimOrLoad(
                any(ApplicationId.class), any(), any(IdempotencyKey.class), any(), any(), any()))
        .willReturn(new IdempotencyStore.ClaimOutcome.Claimed(UUID.randomUUID()));
  }

  @Test
  void shouldCreateRequestWithHistoryAndAuditAndRejectInvalidCurrencyOrAmount() {
    CreatePaymentRequestUseCase useCase = createUseCase();
    given(repository.findActiveByApplicationAndExternalReference(APP, "EXT-1"))
        .willReturn(List.of());

    PaymentRequestView created =
        useCase.execute(
            new CreatePaymentRequestUseCase.Command(
                "idem-1",
                new BigDecimal("100000"),
                "XAF",
                "USER-458",
                "EXT-1",
                "APP-ALPHA",
                "Payment desc",
                "ORANGE_MONEY",
                "https://app.example/return",
                "MERCHANT",
                null,
                null));

    assertThat(created.applicationId()).isEqualTo("APP-ALPHA");
    assertThat(created.status()).isEqualTo("OPEN");
    assertThat(created.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(24)));
    then(repository).should().insert(any(PaymentRequest.class));
    then(historyRepository).should().append(any());
    then(auditLogger).should().log(any());
    then(eventPublisher).shouldHaveNoInteractions();

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new CreatePaymentRequestUseCase.Command(
                        "idem-2",
                        BigDecimal.ZERO,
                        "XAF",
                        "USER-458",
                        "EXT-2",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null)))
        .isInstanceOf(InvalidAmountException.class);

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new CreatePaymentRequestUseCase.Command(
                        "idem-3",
                        new BigDecimal("5000"),
                        "USD",
                        "USER-458",
                        "EXT-3",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null)))
        .isInstanceOf(UnsupportedCurrencyException.class);
  }

  @Test
  void shouldRejectActiveDuplicateExternalRefAndAutoExpireOverdueOneBeforeRecreating() {
    CreatePaymentRequestUseCase useCase = createUseCase();
    PaymentRequest active =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            Money.positive(new BigDecimal("5000"), CurrencyCode.of("XAF")),
            "USER-1",
            "EXT-ACTIVE",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            NOW.plusSeconds(3600),
            NOW);
    given(repository.findActiveByApplicationAndExternalReference(APP, "EXT-ACTIVE"))
        .willReturn(List.of(active));

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new CreatePaymentRequestUseCase.Command(
                        "idem-dup",
                        new BigDecimal("5000"),
                        "XAF",
                        "USER-1",
                        "EXT-ACTIVE",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null)))
        .isInstanceOf(DuplicatePaymentRequestException.class);

    PaymentRequest overdue =
        PaymentRequest.reconstitute(
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            Money.positive(new BigDecimal("5000"), CurrencyCode.of("XAF")),
            "USER-1",
            "EXT-OVERDUE",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            PaymentRequestStatus.OPEN,
            NOW.minusSeconds(60),
            null,
            null,
            null,
            NOW.minusSeconds(3600),
            NOW.minusSeconds(3600));
    given(repository.findActiveByApplicationAndExternalReference(APP, "EXT-OVERDUE"))
        .willReturn(List.of(overdue));

    PaymentRequestView recreated =
        useCase.execute(
            new CreatePaymentRequestUseCase.Command(
                "idem-recreate",
                new BigDecimal("6000"),
                "XAF",
                "USER-1",
                "EXT-OVERDUE",
                null,
                null,
                null,
                null,
                null,
                null,
                null));

    assertThat(recreated.status()).isEqualTo("OPEN");
    assertThat(overdue.getStatus()).isEqualTo(PaymentRequestStatus.EXPIRED);
    then(repository).should().update(overdue);
    then(eventPublisher).should().publishPaymentExpired(any());
    then(repository).should().insert(any(PaymentRequest.class));
  }

  @Test
  void shouldCancelFromApiAndEventIdempotentlyAndExpireOverdueBatch() {
    UUID requestId = UUID.randomUUID();
    PaymentRequest open =
        PaymentRequest.create(
            PaymentRequestId.of(requestId),
            APP,
            Money.positive(new BigDecimal("10000"), CurrencyCode.of("XAF")),
            "USER-1",
            "EXT-CANCEL",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            NOW.plusSeconds(3600),
            NOW);
    given(repository.loadForApplication(PaymentRequestId.of(requestId), APP)).willReturn(open);

    CancelPaymentRequestUseCase cancelUseCase =
        new CancelPaymentRequestUseCase(
            repository,
            historyRepository,
            auditLogger,
            eventPublisher,
            clientContext,
            idempotentExecutor,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, PaymentRequestView.class));

    PaymentRequestView cancelled =
        cancelUseCase.execute(
            new CancelPaymentRequestUseCase.Command("idem-c", requestId, "abandoned", "USER-9"));
    assertThat(cancelled.status()).isEqualTo("CANCELLED");
    then(eventPublisher).should().publishPaymentCancelled(any());

    CancelPaymentRequestFromEventUseCase fromEvent =
        new CancelPaymentRequestFromEventUseCase(
            repository, historyRepository, auditLogger, eventPublisher, clock);
    fromEvent.execute(
        new CancelPaymentRequestFromEventUseCase.Command(
            "evt-1", APP.value(), requestId, "USER-9", "duplicate cancel"));
    // Already CANCELLED -> no second update
    then(repository).should().update(open);

    PaymentRequest overdue =
        PaymentRequest.reconstitute(
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            Money.positive(new BigDecimal("10000"), CurrencyCode.of("XAF")),
            "USER-1",
            "EXT-EXP",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            PaymentRequestStatus.OPEN,
            NOW.minusSeconds(10),
            null,
            null,
            null,
            NOW.minusSeconds(7200),
            NOW.minusSeconds(7200));
    given(repository.findOverdueOpenRequests(NOW, 50)).willReturn(List.of(overdue));

    ExpireOverduePaymentRequestsUseCase expireUseCase =
        new ExpireOverduePaymentRequestsUseCase(
            repository, historyRepository, auditLogger, eventPublisher, 50, clock);
    assertThat(expireUseCase.execute()).isEqualTo(1);
    assertThat(overdue.getStatus()).isEqualTo(PaymentRequestStatus.EXPIRED);
    then(eventPublisher).should().publishPaymentExpired(any());
  }

  @Test
  void shouldReadRequestsAndHistoryScopedToApplication() {
    UUID requestId = UUID.randomUUID();
    PaymentRequest open =
        PaymentRequest.create(
            PaymentRequestId.of(requestId),
            APP,
            Money.positive(new BigDecimal("10000"), CurrencyCode.of("XAF")),
            "USER-1",
            "EXT-R",
            null,
            null,
            null,
            null,
            FeeBearer.MERCHANT,
            null,
            NOW.plusSeconds(3600),
            NOW);
    given(repository.loadForApplication(PaymentRequestId.of(requestId), APP)).willReturn(open);
    given(
            historyRepository.findByEntity(
                eq(APP), eq(PaymentEntityType.PAYMENT_REQUEST), any(), any()))
        .willReturn(List.of());

    PaymentTransactionRepository txRepository = mock(PaymentTransactionRepository.class);
    given(txRepository.findSummariesByPaymentRequestId(eq(APP), any())).willReturn(List.of());
    assertThat(
            new GetPaymentRequestByIdUseCase(clientContext, repository, txRepository)
                .execute(requestId)
                .id())
        .isEqualTo(requestId);
    assertThat(
            new ListPaymentRequestStatusHistoryUseCase(clientContext, repository, historyRepository)
                .execute(requestId, 0, 10))
        .isEmpty();
    then(historyRepository).should(never()).append(any());
  }

  private CreatePaymentRequestUseCase createUseCase() {
    return new CreatePaymentRequestUseCase(
        repository,
        historyRepository,
        auditLogger,
        eventPublisher,
        SupportedCurrencies.fromCodes(List.of("XAF")),
        clientContext,
        idempotentExecutor,
        Duration.ofHours(24),
        clock,
        objectMapper::writeValueAsString,
        json -> objectMapper.readValue(json, PaymentRequestView.class));
  }
}
