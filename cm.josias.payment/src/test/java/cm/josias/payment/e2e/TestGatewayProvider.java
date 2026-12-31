package cm.josias.payment.e2e;

import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderErrorCategory;
import cm.josias.payment.application.outbound.provider.ProviderInitCommand;
import cm.josias.payment.application.outbound.provider.ProviderInitResult;
import cm.josias.payment.application.outbound.provider.ProviderNormalizedError;
import cm.josias.payment.application.outbound.provider.ProviderRefundCommand;
import cm.josias.payment.application.outbound.provider.ProviderRefundResult;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.outbound.provider.RawProviderNotification;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic test gateway behind {@link PaymentProviderGateway} for E2E tests (code {@code
 * TEST_GATEWAY}). Behavior is driven solely by the opaque {@code payerName} marker.
 */
public class TestGatewayProvider implements PaymentProviderGateway {

  public static final String PROVIDER_CODE = "TEST_GATEWAY";

  private final Map<String, Money> amountsByInternalRef = new ConcurrentHashMap<>();
  private final Map<String, String> modeByInternalRef = new ConcurrentHashMap<>();

  @Override
  public String supportedProviderCode() {
    return PROVIDER_CODE;
  }

  @Override
  public ProviderInitResult initiatePayment(
      ProviderConnectionConfig config, ProviderInitCommand command) {
    amountsByInternalRef.put(command.internalReference(), command.amount());
    String mode = command.payerName() == null ? "SUCCEED_ON_VERIFY" : command.payerName();
    modeByInternalRef.put(command.internalReference(), mode);

    if ("FAIL_INIT".equals(mode)) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.FAILED,
          null,
          null,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.REJECTED_BY_PROVIDER, "TEST_DECLINED", "declined", false));
    }
    if ("TIMEOUT_INIT".equals(mode)) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.UNCERTAIN,
          null,
          null,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.TIMEOUT, "TEST_TIMEOUT", "provider timeout", true));
    }
    String redirect =
        command.paymentMethod() == PaymentMethod.CARD
            ? "https://test-gateway.local/checkout/" + command.internalReference()
            : null;
    return new ProviderInitResult(
        NormalizedTransactionStatus.PENDING,
        "TG-" + command.internalReference(),
        "TG-REF-" + command.internalReference(),
        redirect,
        null);
  }

  @Override
  public ProviderStatusResult checkTransactionStatus(
      ProviderConnectionConfig config, ProviderStatusQuery query) {
    Money amount = amountsByInternalRef.get(query.internalReference());
    String mode = modeByInternalRef.getOrDefault(query.internalReference(), "SUCCEED_ON_VERIFY");
    if ("STAY_PENDING".equals(mode)) {
      return new ProviderStatusResult(
          NormalizedTransactionStatus.PENDING,
          query.providerTransactionId(),
          "TG-REF-" + query.internalReference(),
          query.internalReference(),
          amount,
          amount,
          null,
          "PENDING",
          Instant.now(),
          null);
    }
    Money fee = amount == null ? null : Money.nonNegative(new BigDecimal("250"), amount.currency());
    return new ProviderStatusResult(
        NormalizedTransactionStatus.SUCCEEDED,
        query.providerTransactionId() == null
            ? "TG-" + query.internalReference()
            : query.providerTransactionId(),
        "TG-REF-" + query.internalReference(),
        query.internalReference(),
        amount,
        amount,
        fee,
        "approved",
        Instant.now(),
        null);
  }

  @Override
  public ProviderRefundResult initiateRefund(
      ProviderConnectionConfig config, ProviderRefundCommand command) {
    return new ProviderRefundResult(
        NormalizedTransactionStatus.PENDING, "TG-RFD-" + command.internalRefundReference(), null);
  }

  @Override
  public VerifiedProviderNotification verifyAndParseNotification(
      ProviderConnectionConfig config, RawProviderNotification notification) {
    return VerifiedProviderNotification.unauthenticated("not used in T4");
  }
}
