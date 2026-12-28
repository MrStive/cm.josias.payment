package cm.josias.payment.domain.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PaymentCommonValueObjectsTest {

  @Test
  void shouldValidateAndNormalizeApplicationId() {
    assertThat(ApplicationId.of(" APP-ALPHA_01:v2 ").value()).isEqualTo("APP-ALPHA_01:v2");

    assertThatThrownBy(() -> ApplicationId.of("   "))
        .isInstanceOf(InvalidDomainValueException.class)
        .extracting(e -> ((InvalidDomainValueException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-400-002");

    assertThatThrownBy(() -> ApplicationId.of("app with spaces"))
        .isInstanceOf(InvalidDomainValueException.class);

    assertThatThrownBy(() -> ApplicationId.of("a".repeat(101)))
        .isInstanceOf(InvalidDomainValueException.class);
  }

  @Test
  void shouldValidateCurrencyAndSupportedCurrenciesPolicy() {
    CurrencyCode xaf = CurrencyCode.of(" xaf ");
    assertThat(xaf.value()).isEqualTo("XAF");

    assertThatThrownBy(() -> CurrencyCode.of("FCFA"))
        .isInstanceOf(InvalidCurrencyException.class)
        .extracting(e -> ((InvalidCurrencyException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-400-003");

    SupportedCurrencies supported = SupportedCurrencies.fromCodes(List.of("xaf", "eur"));
    assertThat(supported.isSupported(xaf)).isTrue();
    assertThat(supported.requireSupported(CurrencyCode.of("EUR")).value()).isEqualTo("EUR");
    assertThatThrownBy(() -> supported.requireSupported(CurrencyCode.of("USD")))
        .isInstanceOf(UnsupportedCurrencyException.class)
        .extracting(e -> ((UnsupportedCurrencyException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-400-004");
  }

  @Test
  void shouldEnforceMoneyPositiveScaleAndCurrencyMatchingRules() {
    CurrencyCode xaf = CurrencyCode.of("XAF");
    CurrencyCode eur = CurrencyCode.of("EUR");

    Money a = Money.positive(new BigDecimal("100000"), xaf);
    Money b = Money.positive(new BigDecimal("30000"), xaf);
    assertThat(a.subtract(b).equalsAmount(Money.positive(new BigDecimal("70000"), xaf))).isTrue();
    assertThat(a.add(b).equalsAmount(Money.positive(new BigDecimal("130000"), xaf))).isTrue();
    assertThat(a.isGreaterThan(b)).isTrue();
    assertThat(b.isLessThanOrEqualTo(a)).isTrue();

    assertThatThrownBy(() -> Money.positive(BigDecimal.ZERO, xaf))
        .isInstanceOf(InvalidAmountException.class)
        .extracting(e -> ((InvalidAmountException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-400-005");

    assertThatThrownBy(() -> Money.positive(new BigDecimal("-10"), xaf))
        .isInstanceOf(InvalidAmountException.class);

    assertThatThrownBy(() -> b.subtract(a)).isInstanceOf(InvalidAmountException.class);

    assertThatThrownBy(() -> Money.positive(new BigDecimal("1.12345"), xaf))
        .isInstanceOf(InvalidAmountException.class);

    assertThatThrownBy(() -> a.add(Money.positive(new BigDecimal("10"), eur)))
        .isInstanceOf(CurrencyMismatchException.class)
        .extracting(e -> ((CurrencyMismatchException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-400-006");
  }

  @Test
  void shouldPreserveOpaqueReferenceVerbatimAndRejectControlCharsOrOverflow() {
    OpaqueReference ref = OpaqueReference.required("externalReference", "  OP-2026-00125  ", 50);
    assertThat(ref.value()).isEqualTo("  OP-2026-00125  ");
    assertThat(OpaqueReference.optional("description", null, 500)).isNull();
    assertThat(OpaqueReference.optional("description", "", 500)).isNull();
    assertThat(OpaqueReference.optional("description", "a".repeat(400), 500).value()).hasSize(400);

    assertThatThrownBy(() -> OpaqueReference.required("externalReference", "bad\u0000ref"))
        .isInstanceOf(InvalidDomainValueException.class);
    assertThatThrownBy(() -> OpaqueReference.required("externalReference", "x".repeat(51), 50))
        .isInstanceOf(InvalidDomainValueException.class);
  }

  @Test
  void shouldValidateIdempotencyKey() {
    assertThat(IdempotencyKey.of(" key-123 ").value()).isEqualTo("key-123");
    assertThatThrownBy(() -> IdempotencyKey.of(" "))
        .isInstanceOf(InvalidIdempotencyKeyException.class)
        .extracting(e -> ((InvalidIdempotencyKeyException) e).getErrorCode().value())
        .isEqualTo("PAYMENT-400-007");
    assertThatThrownBy(() -> IdempotencyKey.of("bad\nkey"))
        .isInstanceOf(InvalidIdempotencyKeyException.class);
  }
}
