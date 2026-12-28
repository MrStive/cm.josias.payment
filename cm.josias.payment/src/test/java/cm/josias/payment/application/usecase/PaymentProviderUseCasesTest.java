package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.views.AvailablePaymentMethodView;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderAlreadyExistsException;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.provider.ProviderType;
import cm.josias.payment.domain.provider.UnsupportedProviderConnectorException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentProviderUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
  private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

  @Mock private PaymentProviderRepository providerRepository;
  @Mock private PaymentProviderGatewayRegistry gatewayRegistry;
  @Mock private ProviderSecretResolver secretResolver;
  @Mock private PaymentAuditLogger auditLogger;
  @Mock private ClientApplicationContext clientApplicationContext;
  @Mock private IdempotencyStore idempotencyStore;

  @Test
  void shouldRegisterProviderAndWriteAuditLog() {
    IdempotentOperationExecutor executor =
        new IdempotentOperationExecutor(idempotencyStore, CLOCK, Duration.ofHours(24));
    given(idempotencyStore.claimOrLoad(any(), any(), any(), any(), any(), any()))
        .willReturn(new IdempotencyStore.ClaimOutcome.Claimed(UUID.randomUUID()));
    given(gatewayRegistry.isRegistered(ProviderCode.of("FLUTTERWAVE"))).willReturn(true);
    given(
            providerRepository.existsByCodeAndEnvironment(
                ProviderCode.of("FLUTTERWAVE"), ProviderEnvironment.SANDBOX))
        .willReturn(false);
    given(clientApplicationContext.currentAuthenticatedSubject())
        .willReturn(Optional.of("admin-1"));

    RegisterPaymentProviderUseCase useCase =
        new RegisterPaymentProviderUseCase(
            providerRepository,
            gatewayRegistry,
            SupportedCurrencies.fromCodes(List.of("XAF")),
            auditLogger,
            clientApplicationContext,
            executor,
            CLOCK,
            view -> view.id().toString(),
            json -> null);

    PaymentProviderView result =
        useCase.execute(
            new RegisterPaymentProviderUseCase.Command(
                "idem-prov-1",
                "FLUTTERWAVE",
                "Flutterwave Sandbox",
                "AGGREGATOR",
                "SANDBOX",
                "https://api.flutterwave.com",
                "env:FLUTTERWAVE",
                "BEARER_SECRET_KEY",
                List.of("ORANGE_MONEY", "CARD"),
                List.of("XAF"),
                true,
                true,
                true,
                true,
                new BigDecimal("100"),
                new BigDecimal("2800000")));

    assertThat(result.code()).isEqualTo("FLUTTERWAVE");
    then(providerRepository).should().insert(any(PaymentProvider.class));
    ArgumentCaptor<PaymentAuditEntry> auditCaptor =
        ArgumentCaptor.forClass(PaymentAuditEntry.class);
    then(auditLogger).should().log(auditCaptor.capture());
    assertThat(auditCaptor.getValue().action()).isEqualTo("PROVIDER_REGISTERED");
    assertThat(auditCaptor.getValue().actorReference()).isEqualTo("admin-1");
  }

  @Test
  void shouldRejectUnknownConnectorAndDuplicateProvider() {
    IdempotentOperationExecutor executor =
        new IdempotentOperationExecutor(idempotencyStore, CLOCK, Duration.ofHours(24));
    given(idempotencyStore.claimOrLoad(any(), any(), any(), any(), any(), any()))
        .willReturn(new IdempotencyStore.ClaimOutcome.Claimed(UUID.randomUUID()));
    given(gatewayRegistry.isRegistered(ProviderCode.of("UNKNOWN"))).willReturn(false);

    RegisterPaymentProviderUseCase useCase =
        new RegisterPaymentProviderUseCase(
            providerRepository,
            gatewayRegistry,
            SupportedCurrencies.fromCodes(List.of("XAF")),
            auditLogger,
            clientApplicationContext,
            executor,
            CLOCK,
            view -> view.id().toString(),
            json -> null);

    assertThatThrownBy(
            () ->
                useCase.execute(
                    new RegisterPaymentProviderUseCase.Command(
                        "idem-1",
                        "UNKNOWN",
                        "Unknown",
                        "AGGREGATOR",
                        "SANDBOX",
                        "https://example.com",
                        "env:UNKNOWN",
                        "BEARER_SECRET_KEY",
                        List.of("CARD"),
                        List.of("XAF"),
                        true,
                        false,
                        false,
                        false,
                        null,
                        null)))
        .isInstanceOf(UnsupportedProviderConnectorException.class);
    then(providerRepository).should(never()).insert(any());

    given(gatewayRegistry.isRegistered(ProviderCode.of("FLUTTERWAVE"))).willReturn(true);
    given(
            providerRepository.existsByCodeAndEnvironment(
                ProviderCode.of("FLUTTERWAVE"), ProviderEnvironment.SANDBOX))
        .willReturn(true);
    assertThatThrownBy(
            () ->
                useCase.execute(
                    new RegisterPaymentProviderUseCase.Command(
                        "idem-2",
                        "FLUTTERWAVE",
                        "Flw",
                        "AGGREGATOR",
                        "SANDBOX",
                        "https://api.flutterwave.com",
                        "env:FLUTTERWAVE",
                        "BEARER_SECRET_KEY",
                        List.of("CARD"),
                        List.of("XAF"),
                        true,
                        true,
                        true,
                        true,
                        null,
                        null)))
        .isInstanceOf(PaymentProviderAlreadyExistsException.class);
  }

  @Test
  void shouldToggleActivationAndWriteAuditEntry() {
    UUID id = UUID.randomUUID();
    PaymentProvider existing = sampleProvider(id, "FLUTTERWAVE", true);
    given(providerRepository.load(PaymentProviderId.of(id))).willReturn(existing);
    given(providerRepository.update(existing)).willReturn(existing);
    given(clientApplicationContext.currentAuthenticatedSubject()).willReturn(Optional.of("ops-1"));

    ChangePaymentProviderActivationUseCase useCase =
        new ChangePaymentProviderActivationUseCase(
            providerRepository, auditLogger, clientApplicationContext, CLOCK);

    PaymentProviderView result =
        useCase.execute(
            new ChangePaymentProviderActivationUseCase.Command(id, false, "maintenance"));

    assertThat(result.active()).isFalse();
    ArgumentCaptor<PaymentAuditEntry> captor = ArgumentCaptor.forClass(PaymentAuditEntry.class);
    then(auditLogger).should().log(captor.capture());
    assertThat(captor.getValue().action()).isEqualTo("PROVIDER_DEACTIVATED");
    assertThat(captor.getValue().previousState()).isEqualTo("ACTIVE");
    assertThat(captor.getValue().newState()).isEqualTo("INACTIVE");
    assertThat(captor.getValue().reason()).isEqualTo("maintenance");
  }

  @Test
  void shouldReturnOnlyOperationalAndProvisionedPaymentMethods() {
    PaymentProvider healthy = sampleProvider(UUID.randomUUID(), "FLUTTERWAVE", true);
    PaymentProvider openCircuit = sampleProvider(UUID.randomUUID(), "OPEN_CB", true);
    PaymentProvider missingSecrets = sampleProvider(UUID.randomUUID(), "NO_SECRET", true);
    given(providerRepository.findActiveByEnvironment(ProviderEnvironment.SANDBOX))
        .willReturn(List.of(healthy, openCircuit, missingSecrets));
    given(gatewayRegistry.isOperational(ProviderCode.of("FLUTTERWAVE"))).willReturn(true);
    given(gatewayRegistry.isOperational(ProviderCode.of("OPEN_CB"))).willReturn(false);
    given(gatewayRegistry.isOperational(ProviderCode.of("NO_SECRET"))).willReturn(true);
    given(
            secretResolver.hasRequiredSecrets(
                "env:FLUTTERWAVE",
                ProviderEnvironment.SANDBOX,
                ProviderAuthMechanism.BEARER_SECRET_KEY))
        .willReturn(true);
    given(
            secretResolver.hasRequiredSecrets(
                "env:NO_SECRET",
                ProviderEnvironment.SANDBOX,
                ProviderAuthMechanism.BEARER_SECRET_KEY))
        .willReturn(false);

    ListAvailablePaymentMethodsUseCase useCase =
        new ListAvailablePaymentMethodsUseCase(
            providerRepository,
            gatewayRegistry,
            secretResolver,
            SupportedCurrencies.fromCodes(List.of("XAF")),
            ProviderEnvironment.SANDBOX);

    List<AvailablePaymentMethodView> methods = useCase.execute("XAF");

    assertThat(methods)
        .extracting(AvailablePaymentMethodView::providerCode)
        .containsOnly("FLUTTERWAVE");
    assertThat(methods)
        .extracting(AvailablePaymentMethodView::paymentMethod)
        .containsExactly("CARD", "ORANGE_MONEY");
  }

  private static PaymentProvider sampleProvider(UUID id, String code, boolean active) {
    return PaymentProvider.create(
        PaymentProviderId.of(id),
        ProviderCode.of(code),
        code,
        ProviderType.AGGREGATOR,
        ProviderEnvironment.SANDBOX,
        active,
        "https://api.flutterwave.com",
        "env:" + code,
        ProviderAuthMechanism.BEARER_SECRET_KEY,
        Set.of(PaymentMethod.CARD, PaymentMethod.ORANGE_MONEY),
        Set.of(CurrencyCode.of("XAF")),
        true,
        true,
        true,
        new BigDecimal("100"),
        new BigDecimal("2800000"),
        NOW);
  }
}
