package cm.josias.payment.domain.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.FeeBearer;
import cm.josias.payment.domain.common.InvalidAmountException;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentRequestTest {

  private static final Instant NOW = Instant.parse("2026-12-31T10:00:00Z");
  private static final Instant EXPIRES = NOW.plus(Duration.ofHours(24));
  private static final ApplicationId APP = ApplicationId.of("APP-ALPHA");
  private static final CurrencyCode XAF = CurrencyCode.of("XAF");

  @Test
  void shouldCreateOpenRequestPreservingOpaqueReferencesVerbatim() {
    PaymentRequest request =
        PaymentRequest.create(
            PaymentRequestId.of(UUID.randomUUID()),
            APP,
            Money.positive(new BigDecimal("100000"), XAF),
            "  USER-458  ",
            "OP-2026-00125",
            "APPLICATION-A",
            "Opaque reference description",
            PaymentMethod.ORANGE_MONEY,
            "https://client.example.cm/return",
            null,
            "RS_SUB_1",
            EXPIRES,
            NOW);

    assertThat(request.getStatus()).isEqualTo(PaymentRequestStatus.OPEN);
    assertThat(request.getPayerReference().value()).isEqualTo("  USER-458  ");
    assertThat(request.getExternalReference().value()).isEqualTo("OP-2026-00125");
    assertThat(request.getSourceSystem().value()).isEqualTo("APPLICATION-A");
    assertThat(request.getDescription().value()).isEqualTo("Opaque reference description");
    assertThat(request.getFeeBearer()).isEqualTo(FeeBearer.MERCHANT);
    assertThat(request.getPreferredMethod()).isEqualTo(PaymentMethod.ORANGE_MONEY);
    assertThat(request.getReturnUrl()).isEqualTo("https://client.example.cm/return");
    assertThat(request.getSubaccountId().value()).isEqualTo("RS_SUB_1");
    assertThat(request.isOverdueAt(NOW)).isFalse();
    assertThat(request.isOverdueAt(EXPIRES)).isTrue();
  }

  @Test
  void shouldRejectNonPositiveAmountInvalidReturnUrlAndPastExpiry() {
    assertThatThrownBy(
            () ->
                PaymentRequest.create(
                    PaymentRequestId.of(UUID.randomUUID()),
                    APP,
                    Money.zero(XAF),
                    "USER-1",
                    "EXT-1",
                    null,
                    null,
                    null,
                    null,
                    FeeBearer.MERCHANT,
                    null,
                    EXPIRES,
                    NOW))
        .isInstanceOf(InvalidAmountException.class);

    assertThatThrownBy(
            () ->
                PaymentRequest.create(
                    PaymentRequestId.of(UUID.randomUUID()),
                    APP,
                    Money.positive(new BigDecimal("1000"), XAF),
                    "USER-1",
                    "EXT-1",
                    null,
                    null,
                    null,
                    "ftp://bad.example.com/callback",
                    FeeBearer.MERCHANT,
                    null,
                    EXPIRES,
                    NOW))
        .isInstanceOf(InvalidDomainValueException.class)
        .hasMessageContaining("http or https");

    assertThatThrownBy(
            () ->
                PaymentRequest.create(
                    PaymentRequestId.of(UUID.randomUUID()),
                    APP,
                    Money.positive(new BigDecimal("1000"), XAF),
                    "USER-1",
                    "EXT-1",
                    null,
                    null,
                    null,
                    "https://user:pass@bad.example.com/callback",
                    FeeBearer.MERCHANT,
                    null,
                    EXPIRES,
                    NOW))
        .isInstanceOf(InvalidDomainValueException.class)
        .hasMessageContaining("credentials");

    assertThatThrownBy(
            () ->
                PaymentRequest.create(
                    PaymentRequestId.of(UUID.randomUUID()),
                    APP,
                    Money.positive(new BigDecimal("1000"), XAF),
                    "USER-1",
                    "EXT-1",
                    null,
                    null,
                    null,
                    null,
                    FeeBearer.MERCHANT,
                    null,
                    NOW,
                    NOW))
        .isInstanceOf(InvalidDomainValueException.class)
        .hasMessageContaining("strictly after");
  }

  @Test
  void shouldAllowValidLifecycleTransitionsAndRejectInvalidOnes() {
    PaymentRequest req = newOpenRequest();

    req.markProcessing(NOW.plusSeconds(10));
    assertThat(req.getStatus()).isEqualTo(PaymentRequestStatus.PROCESSING);
    assertThatThrownBy(() -> req.cancel("cannot cancel processing", NOW.plusSeconds(15)))
        .isInstanceOf(InvalidPaymentRequestStateException.class);
    assertThatThrownBy(() -> req.expire(EXPIRES.plusSeconds(10)))
        .isInstanceOf(InvalidPaymentRequestStateException.class);

    req.reopenAfterFailedAttempt(NOW.plusSeconds(20));
    assertThat(req.getStatus()).isEqualTo(PaymentRequestStatus.OPEN);

    req.markCompleted(NOW.plusSeconds(30));
    assertThat(req.getStatus()).isEqualTo(PaymentRequestStatus.COMPLETED);
    assertThatThrownBy(() -> req.ensureUsableForNewAttempt(NOW.plusSeconds(40)))
        .isInstanceOf(InvalidPaymentRequestStateException.class);
    assertThatThrownBy(() -> req.cancel("already completed", NOW.plusSeconds(40)))
        .isInstanceOf(InvalidPaymentRequestStateException.class);

    PaymentRequest toCancel = newOpenRequest();
    PaymentCancelledEvent cancelled = toCancel.cancel("caller requested", NOW.plusSeconds(50));
    assertThat(toCancel.getStatus()).isEqualTo(PaymentRequestStatus.CANCELLED);
    assertThat(cancelled.reason()).isEqualTo("caller requested");
    assertThat(cancelled.cancelledAt()).isEqualTo(NOW.plusSeconds(50));
    assertThatThrownBy(() -> toCancel.markCompleted(NOW.plusSeconds(60)))
        .isInstanceOf(InvalidPaymentRequestStateException.class);

    PaymentRequest toExpire = newOpenRequest();
    assertThatThrownBy(() -> toExpire.expire(NOW.plusSeconds(50)))
        .isInstanceOf(InvalidPaymentRequestStateException.class);
    PaymentExpiredEvent expired = toExpire.expire(EXPIRES);
    assertThat(toExpire.getStatus()).isEqualTo(PaymentRequestStatus.EXPIRED);
    assertThat(expired.expiredAt()).isEqualTo(EXPIRES);
    assertThatThrownBy(() -> toExpire.ensureUsableForNewAttempt(EXPIRES.plusSeconds(1)))
        .isInstanceOf(PaymentRequestExpiredException.class);
  }

  @Test
  void shouldExpireWhenReopeningOverdueProcessingRequest() {
    PaymentRequest req = newOpenRequest();
    req.markProcessing(NOW.plusSeconds(10));
    req.reopenAfterFailedAttempt(EXPIRES.plusSeconds(5));
    assertThat(req.getStatus()).isEqualTo(PaymentRequestStatus.EXPIRED);
    assertThat(req.getExpiredAt()).isEqualTo(EXPIRES.plusSeconds(5));
  }

  private static PaymentRequest newOpenRequest() {
    return PaymentRequest.create(
        PaymentRequestId.of(UUID.randomUUID()),
        APP,
        Money.positive(new BigDecimal("25000"), XAF),
        "USER-101",
        "EXT-101",
        "APP-ALPHA",
        null,
        null,
        null,
        FeeBearer.MERCHANT,
        null,
        EXPIRES,
        NOW);
  }
}
