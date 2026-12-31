package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.ManualPaymentCorrectionRepository;
import cm.josias.payment.application.outbound.ManualPaymentRepository;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.RefundRepository;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.views.ManualPaymentView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.manual.ManualPayment;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ManualPaymentUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-31T12:00:00Z");
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  private ClientApplicationContext clientContext;
  private ManualPaymentRepository repository;
  private ManualPaymentCorrectionRepository correctionRepository;
  private PaymentEvidenceRepository evidenceRepository;
  private PaymentStatusHistoryRepository historyRepository;
  private PaymentAuditLogger auditLogger;
  private DomainEventPublisher eventPublisher;
  private IdempotencyStore idempotencyStore;
  private ObjectMapper objectMapper;
  private Clock clock;
  private IdempotentOperationExecutor idempotentExecutor;

  @BeforeEach
  void setUp() {
    clientContext = mock(ClientApplicationContext.class);
    repository = mock(ManualPaymentRepository.class);
    correctionRepository = mock(ManualPaymentCorrectionRepository.class);
    evidenceRepository = mock(PaymentEvidenceRepository.class);
    historyRepository = mock(PaymentStatusHistoryRepository.class);
    auditLogger = mock(PaymentAuditLogger.class);
    eventPublisher = mock(DomainEventPublisher.class);
    idempotencyStore = mock(IdempotencyStore.class);
    objectMapper = new ObjectMapper();
    clock = Clock.fixed(NOW, ZoneOffset.UTC);
    idempotentExecutor =
        new IdempotentOperationExecutor(idempotencyStore, clock, Duration.ofHours(24));

    given(clientContext.requireCurrentApplicationId()).willReturn(APP);
    given(idempotencyStore.claimOrLoad(any(), any(), any(), any(), any(), any()))
        .willReturn(new IdempotencyStore.ClaimOutcome.Claimed(UUID.randomUUID()));
  }

  @Test
  void shouldRecordCashWithDuplicateWarningWithoutRejectingAndAttachEvidence() {
    ManualPayment existing =
        ManualPayment.record(
                ManualPaymentId.of(UUID.randomUUID()),
                APP,
                Money.positive(new BigDecimal("100000"), XAF),
                PaymentMethod.CASH,
                "USER-458",
                "OP-2026-00125",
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
    given(repository.findPotentialDuplicates(any(), any(), any(), any(), any()))
        .willReturn(List.of(existing));

    var useCase =
        new RecordManualPaymentUseCase(
            clientContext,
            repository,
            evidenceRepository,
            historyRepository,
            auditLogger,
            eventPublisher,
            SupportedCurrencies.fromCodes(List.of("XAF")),
            idempotentExecutor,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, ManualPaymentView.class));

    ManualPaymentView view =
        useCase.execute(
            new RecordManualPaymentUseCase.Command(
                "idem-mp-1",
                new BigDecimal("100000"),
                "XAF",
                "CASH",
                "USER-458",
                "OP-2026-00125",
                "APP-ALPHA",
                null,
                "ADMIN-12",
                "2026-12-23T10:30:00+01:00",
                "Cash",
                false,
                List.of(
                    new RecordManualPaymentUseCase.EvidenceInput(
                        "s3://bucket/recu.pdf", "application/pdf", "ADMIN-12"))));

    assertThat(view.status()).isEqualTo("RECORDED");
    assertThat(view.potentialDuplicate()).isTrue();
    assertThat(view.duplicateWarning()).contains(existing.getId().value().toString());
    then(repository).should().insert(any());
    then(evidenceRepository).should().append(any());
    then(eventPublisher).should().publishPaymentRecorded(any());
  }

  @Test
  void shouldValidateRejectCorrectAndCancelManualPayment() {
    ManualPayment pending =
        ManualPayment.record(
                ManualPaymentId.of(UUID.randomUUID()),
                APP,
                Money.positive(new BigDecimal("50000"), XAF),
                PaymentMethod.ORANGE_MONEY,
                "USER-1",
                "EXT-M-1",
                "APP-ALPHA",
                "OM-EXT-99",
                "ADMIN-1",
                NOW,
                "External OM",
                true,
                false,
                null,
                NOW)
            .payment();
    given(repository.loadForApplication(pending.getId(), APP)).willReturn(pending);

    var validateUseCase =
        new ValidateManualPaymentUseCase(
            clientContext,
            repository,
            historyRepository,
            auditLogger,
            eventPublisher,
            idempotentExecutor,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, ManualPaymentView.class));
    var validated =
        validateUseCase.execute(
            new ValidateManualPaymentUseCase.Command(
                "idem-v", pending.getId().value(), "CHECKER-1", "confirmed"));
    assertThat(validated.status()).isEqualTo("VALIDATED");
    then(eventPublisher).should().publishPaymentValidated(any());

    var correctUseCase =
        new CorrectManualPaymentUseCase(
            clientContext,
            repository,
            correctionRepository,
            auditLogger,
            eventPublisher,
            SupportedCurrencies.fromCodes(List.of("XAF")),
            idempotentExecutor,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, ManualPaymentView.class));
    var corrected =
        correctUseCase.execute(
            new CorrectManualPaymentUseCase.Command(
                "idem-c",
                pending.getId().value(),
                "ADMIN-2",
                "Fix amount",
                new BigDecimal("48000"),
                "XAF",
                "ORANGE_MONEY",
                "USER-1",
                "EXT-M-1",
                "OM-EXT-99",
                "2026-12-31T12:00:00Z",
                "Fixed"));
    assertThat(corrected.amount()).isEqualByComparingTo("48000");
    then(correctionRepository).should().append(any());
    then(eventPublisher).should().publishPaymentRecordCorrected(any());

    var cancelUseCase =
        new CancelManualPaymentUseCase(
            clientContext,
            repository,
            mock(RefundRepository.class),
            historyRepository,
            auditLogger,
            eventPublisher,
            idempotentExecutor,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, ManualPaymentView.class));
    var cancelled =
        cancelUseCase.execute(
            new CancelManualPaymentUseCase.Command(
                "idem-x", pending.getId().value(), "ADMIN-3", "Duplicate entry"));
    assertThat(cancelled.status()).isEqualTo("CANCELLED");
    then(eventPublisher).should().publishPaymentRecordCancelled(any());

    // Reject path on a fresh pending payment
    ManualPayment pending2 =
        ManualPayment.record(
                ManualPaymentId.of(UUID.randomUUID()),
                APP,
                Money.positive(new BigDecimal("10000"), XAF),
                PaymentMethod.BANK_DEPOSIT,
                "USER-2",
                "EXT-M-2",
                "APP-ALPHA",
                null,
                "ADMIN-1",
                NOW,
                null,
                true,
                false,
                null,
                NOW)
            .payment();
    given(repository.loadForApplication(pending2.getId(), APP)).willReturn(pending2);
    var rejectUseCase =
        new RejectManualPaymentUseCase(
            clientContext,
            repository,
            historyRepository,
            auditLogger,
            eventPublisher,
            idempotentExecutor,
            clock,
            objectMapper::writeValueAsString,
            json -> objectMapper.readValue(json, ManualPaymentView.class));
    var rejected =
        rejectUseCase.execute(
            new RejectManualPaymentUseCase.Command(
                "idem-r", pending2.getId().value(), "CHECKER-2", "Proof unreadable"));
    assertThat(rejected.status()).isEqualTo("REJECTED");
    then(eventPublisher).should().publishPaymentRejected(any());
  }
}
