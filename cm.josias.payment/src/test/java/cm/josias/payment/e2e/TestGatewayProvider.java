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
import cm.josias.payment.application.outbound.provider.ProviderStatementQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.outbound.provider.RawProviderNotification;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Deterministic test gateway behind {@link PaymentProviderGateway} for E2E tests (code {@code
 * TEST_GATEWAY}). Behavior is driven solely by the opaque {@code payerName} marker.
 */
public class TestGatewayProvider implements PaymentProviderGateway {

  public static final String PROVIDER_CODE = "TEST_GATEWAY";
  public static final String WEBHOOK_SECRET = "test-only-tg-hash";

  private final ObjectMapper objectMapper;
  private final Map<String, Money> amountsByInternalRef = new ConcurrentHashMap<>();
  private final Map<String, String> modeByInternalRef = new ConcurrentHashMap<>();
  private final Set<String> failedOnceRefs = ConcurrentHashMap.newKeySet();

  public TestGatewayProvider(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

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
    if ("FAIL_VERIFY_ONCE".equals(mode) && failedOnceRefs.add(query.internalReference())) {
      return new ProviderStatusResult(
          NormalizedTransactionStatus.UNCERTAIN,
          query.providerTransactionId(),
          "TG-REF-" + query.internalReference(),
          query.internalReference(),
          null,
          null,
          null,
          null,
          Instant.now(),
          new ProviderNormalizedError(
              ProviderErrorCategory.TIMEOUT,
              "TEST_VERIFY_TIMEOUT",
              "transient verify error",
              true));
    }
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
    if ("MISMATCH_AMOUNT_ON_VERIFY".equals(mode) && amount != null) {
      Money mismatched = Money.nonNegative(amount.amount().add(BigDecimal.ONE), amount.currency());
      return new ProviderStatusResult(
          NormalizedTransactionStatus.SUCCEEDED,
          query.providerTransactionId(),
          "TG-REF-" + query.internalReference(),
          query.internalReference(),
          mismatched,
          mismatched,
          null,
          "approved",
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
  public List<ProviderStatusResult> listTransactions(
      ProviderConnectionConfig config, ProviderStatementQuery query) {
    return amountsByInternalRef.entrySet().stream()
        .map(
            entry ->
                new ProviderStatusResult(
                    NormalizedTransactionStatus.SUCCEEDED,
                    "TG-" + entry.getKey(),
                    "TG-REF-" + entry.getKey(),
                    entry.getKey(),
                    entry.getValue(),
                    entry.getValue(),
                    null,
                    "approved",
                    Instant.now(),
                    null))
        .toList();
  }

  @Override
  public VerifiedProviderNotification verifyAndParseNotification(
      ProviderConnectionConfig config, RawProviderNotification notification) {
    String provided = notification.headersLowercase().get("x-test-webhook-secret");
    if (provided == null
        || !MessageDigest.isEqual(
            provided.getBytes(StandardCharsets.UTF_8),
            WEBHOOK_SECRET.getBytes(StandardCharsets.UTF_8))) {
      return VerifiedProviderNotification.unauthenticated("invalid x-test-webhook-secret");
    }
    try {
      JsonNode root = objectMapper.readTree(notification.rawBody());
      String eventType = root.hasNonNull("event") ? root.get("event").asString() : null;
      JsonNode data = root.get("data");
      if (data == null || data.isNull()) {
        return new VerifiedProviderNotification(
            true, eventType, null, null, null, null, null, null, "missing data");
      }
      String eventId = data.hasNonNull("eventId") ? data.get("eventId").asString() : null;
      String txId = data.hasNonNull("id") ? data.get("id").asString() : null;
      String txRef = data.hasNonNull("tx_ref") ? data.get("tx_ref").asString() : null;
      String flwRef = data.hasNonNull("flw_ref") ? data.get("flw_ref").asString() : null;
      NormalizedTransactionStatus reported = null;
      if (data.hasNonNull("status")) {
        reported =
            switch (data.get("status").asString().toLowerCase()) {
              case "successful", "succeeded" -> NormalizedTransactionStatus.SUCCEEDED;
              case "failed" -> NormalizedTransactionStatus.FAILED;
              default -> NormalizedTransactionStatus.PENDING;
            };
      }
      Money amount = null;
      if (data.hasNonNull("amount") && data.hasNonNull("currency")) {
        amount =
            Money.nonNegative(
                data.get("amount").decimalValue(),
                CurrencyCode.of(data.get("currency").asString()));
      }
      return new VerifiedProviderNotification(
          true, eventType, eventId, txId, flwRef, txRef, reported, amount, null);
    } catch (JacksonException ex) {
      return new VerifiedProviderNotification(
          true, null, null, null, null, null, null, null, "unreadable webhook payload");
    }
  }
}
