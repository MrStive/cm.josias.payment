package cm.josias.payment.domain.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentProviderTest {

  private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

  @Test
  void shouldCreateValidProviderAndEvaluateSupportAndBounds() {
    PaymentProvider provider =
        PaymentProvider.create(
            PaymentProviderId.of(UUID.randomUUID()),
            ProviderCode.of("flutterwave"),
            "Flutterwave CM",
            ProviderType.AGGREGATOR,
            ProviderEnvironment.SANDBOX,
            true,
            "https://api.flutterwave.com/",
            "env:FLUTTERWAVE",
            ProviderAuthMechanism.BEARER_SECRET_KEY,
            Set.of(PaymentMethod.ORANGE_MONEY, PaymentMethod.CARD),
            Set.of(CurrencyCode.of("XAF")),
            true,
            true,
            true,
            new BigDecimal("100"),
            new BigDecimal("2800000"),
            NOW);

    assertThat(provider.getCode().value()).isEqualTo("FLUTTERWAVE");
    assertThat(provider.getBaseUrl()).isEqualTo("https://api.flutterwave.com");
    assertThat(provider.supports(PaymentMethod.ORANGE_MONEY, CurrencyCode.of("XAF"))).isTrue();
    assertThat(provider.supports(PaymentMethod.CASH, CurrencyCode.of("XAF"))).isFalse();
    assertThat(provider.supports(PaymentMethod.CARD, CurrencyCode.of("EUR"))).isFalse();
    assertThat(
            provider.isAmountWithinBounds(
                Money.positive(new BigDecimal("100"), CurrencyCode.of("XAF"))))
        .isTrue();
    assertThat(
            provider.isAmountWithinBounds(
                Money.positive(new BigDecimal("50"), CurrencyCode.of("XAF"))))
        .isFalse();
    assertThat(
            provider.isAmountWithinBounds(
                Money.positive(new BigDecimal("3000000"), CurrencyCode.of("XAF"))))
        .isFalse();

    provider.changeActivation(false, NOW.plusSeconds(60));
    assertThat(provider.isActive()).isFalse();
    assertThat(provider.supports(PaymentMethod.ORANGE_MONEY, CurrencyCode.of("XAF"))).isFalse();
  }

  @Test
  void shouldRejectRawSecretsInConfigurationReference() {
    assertThatThrownBy(
            () -> createWith("env:FLUTTERWAVE", "https://api.flutterwave.com", "FLWSECK_TEST-abc"))
        .isInstanceOf(InvalidDomainValueException.class);
    assertThatThrownBy(
            () -> createWith("sk_live_123", "https://api.flutterwave.com", "sk_live_123"))
        .isInstanceOf(InvalidDomainValueException.class);
    assertThatThrownBy(() -> createWith("plain-ref", "https://api.flutterwave.com", "plain-ref"))
        .isInstanceOf(InvalidDomainValueException.class);
  }

  @Test
  void shouldRejectInvalidBaseUrlOrEmbeddedCredentialsOrInvalidBounds() {
    assertThatThrownBy(
            () ->
                createWith(
                    "env:FLUTTERWAVE", "https://user:pass@api.flutterwave.com", "env:FLUTTERWAVE"))
        .isInstanceOf(InvalidDomainValueException.class);
    assertThatThrownBy(
            () -> createWith("env:FLUTTERWAVE", "ftp://api.flutterwave.com", "env:FLUTTERWAVE"))
        .isInstanceOf(InvalidDomainValueException.class);
    assertThatThrownBy(
            () ->
                PaymentProvider.create(
                    PaymentProviderId.of(UUID.randomUUID()),
                    ProviderCode.of("FLUTTERWAVE"),
                    "Bad Bounds",
                    ProviderType.AGGREGATOR,
                    ProviderEnvironment.SANDBOX,
                    true,
                    "https://api.flutterwave.com",
                    "env:FLUTTERWAVE",
                    ProviderAuthMechanism.BEARER_SECRET_KEY,
                    Set.of(PaymentMethod.CARD),
                    Set.of(CurrencyCode.of("XAF")),
                    true,
                    true,
                    false,
                    new BigDecimal("5000"),
                    new BigDecimal("100"),
                    NOW))
        .isInstanceOf(InvalidDomainValueException.class);
  }

  private static PaymentProvider createWith(String unused, String baseUrl, String configRef) {
    return PaymentProvider.create(
        PaymentProviderId.of(UUID.randomUUID()),
        ProviderCode.of("FLUTTERWAVE"),
        "Flutterwave",
        ProviderType.AGGREGATOR,
        ProviderEnvironment.SANDBOX,
        true,
        baseUrl,
        configRef,
        ProviderAuthMechanism.BEARER_SECRET_KEY,
        Set.of(PaymentMethod.CARD),
        Set.of(CurrencyCode.of("XAF")),
        true,
        true,
        false,
        null,
        null,
        NOW);
  }
}
