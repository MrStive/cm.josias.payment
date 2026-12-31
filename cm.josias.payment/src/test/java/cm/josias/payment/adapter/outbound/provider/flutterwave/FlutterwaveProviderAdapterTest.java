package cm.josias.payment.adapter.outbound.provider.flutterwave;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.adapter.outbound.provider.DefaultPaymentProviderGatewayRegistry;
import cm.josias.payment.adapter.outbound.provider.simulated.SimulatedProviderGateway;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderErrorCategory;
import cm.josias.payment.application.outbound.provider.ProviderInitCommand;
import cm.josias.payment.application.outbound.provider.ProviderInitResult;
import cm.josias.payment.application.outbound.provider.ProviderRefundCommand;
import cm.josias.payment.application.outbound.provider.ProviderRefundResult;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.outbound.provider.RawProviderNotification;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class FlutterwaveProviderAdapterTest {

  private static final String TEST_SECRET = "test-flw-secret-value";
  private static final String TEST_WEBHOOK_HASH = "test-flw-webhook-hash";

  private HttpServer server;
  private ExecutorService executor;
  private String baseUrl;
  private CircuitBreakerRegistry circuitBreakerRegistry;
  private FlutterwaveProviderAdapter adapter;
  private ProviderConnectionConfig config;

  @BeforeEach
  void setUp() throws IOException {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    executor = Executors.newCachedThreadPool();
    server.setExecutor(executor);
    server.start();
    baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();

    circuitBreakerRegistry =
        CircuitBreakerRegistry.of(
            CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .minimumNumberOfCalls(2)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .build());
    RetryRegistry retryRegistry =
        RetryRegistry.of(
            RetryConfig.custom().maxAttempts(2).waitDuration(Duration.ofMillis(10)).build());

    ProviderSecretResolver secretResolver =
        new ProviderSecretResolver() {
          @Override
          public String resolveApiSecretKey(
              String configurationReference, ProviderEnvironment environment) {
            return TEST_SECRET;
          }

          @Override
          public String resolveWebhookSecretHash(
              String configurationReference, ProviderEnvironment environment) {
            return TEST_WEBHOOK_HASH;
          }

          @Override
          public boolean hasRequiredSecrets(
              String configurationReference,
              ProviderEnvironment environment,
              ProviderAuthMechanism authMechanism) {
            return true;
          }
        };

    adapter =
        new FlutterwaveProviderAdapter(
            new ObjectMapper(),
            secretResolver,
            circuitBreakerRegistry.circuitBreaker("FLUTTERWAVE"),
            retryRegistry.retry("FLUTTERWAVE-READ"),
            5000,
            10000);
    config =
        new ProviderConnectionConfig(
            ProviderCode.of("FLUTTERWAVE"),
            ProviderEnvironment.SANDBOX,
            baseUrl,
            "env:FLUTTERWAVE",
            true,
            true,
            true);
  }

  @AfterEach
  void tearDown() {
    server.stop(0);
    executor.shutdownNow();
  }

  @Test
  void shouldInitiateDirectOrangeMoneyAsPendingWithBearerAuth() {
    AtomicReference<String> authHeader = new AtomicReference<>();
    AtomicReference<String> query = new AtomicReference<>();
    AtomicReference<String> requestBody = new AtomicReference<>();
    server.createContext(
        "/v3/charges",
        exchange -> {
          authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
          query.set(exchange.getRequestURI().getQuery());
          requestBody.set(
              new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          respondJson(
              exchange,
              200,
              """
              {
                "status": "success",
                "message": "Charge initiated",
                "data": {
                  "id": 987654,
                  "tx_ref": "ATT-001",
                  "flw_ref": "FLW-REF-001",
                  "amount": 50000,
                  "currency": "XAF",
                  "status": "pending"
                }
              }
              """);
        });

    ProviderInitResult result =
        adapter.initiatePayment(
            config,
            new ProviderInitCommand(
                "ATT-001",
                Money.positive(new BigDecimal("50000"), CurrencyCode.of("XAF")),
                PaymentMethod.ORANGE_MONEY,
                "https://app.example/return",
                "payer@example.cm",
                "237690000000",
                "John Payer",
                "CM",
                null,
                Map.of("opaque_ref", "REF-1")));

    assertThat(authHeader.get()).isEqualTo("Bearer " + TEST_SECRET);
    assertThat(query.get()).isEqualTo("type=mobile_money_franco");
    assertThat(requestBody.get()).contains("ORANGEMONEY").contains("ATT-001");
    assertThat(result.status()).isEqualTo(NormalizedTransactionStatus.PENDING);
    assertThat(result.providerTransactionId()).isEqualTo("987654");
    assertThat(result.providerReference()).isEqualTo("FLW-REF-001");
  }

  @Test
  void shouldInitiateHostedCardCheckoutWithSubaccountSplit() {
    AtomicReference<String> body = new AtomicReference<>();
    server.createContext(
        "/v3/payments",
        exchange -> {
          body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
          respondJson(
              exchange,
              200,
              """
              {
                "status": "success",
                "message": "Hosted Link",
                "data": {
                  "link": "https://checkout.flutterwave.com/v3/hosted/pay/abc123"
                }
              }
              """);
        });

    ProviderInitResult result =
        adapter.initiatePayment(
            config,
            new ProviderInitCommand(
                "ATT-CARD-1",
                Money.positive(new BigDecimal("100000"), CurrencyCode.of("XAF")),
                PaymentMethod.CARD,
                "https://app.example/return",
                "payer@example.cm",
                null,
                "Jane Payer",
                "CM",
                "RS_SUB_123",
                Map.of()));

    assertThat(body.get()).contains("RS_SUB_123").contains("\"payment_options\":\"card\"");
    assertThat(result.status()).isEqualTo(NormalizedTransactionStatus.PENDING);
    assertThat(result.redirectUrl())
        .isEqualTo("https://checkout.flutterwave.com/v3/hosted/pay/abc123");
  }

  @Test
  void shouldTreatTimeoutAsUncertainAndTripCircuitBreakerWithoutAffectingOtherProviders() {
    server.createContext(
        "/v3/payments",
        exchange -> {
          exchange.getRequestBody().readAllBytes();
          try {
            Thread.sleep(700);
          } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
          }
          respondJson(exchange, 200, "{\"status\":\"success\"}");
        });

    ProviderInitCommand command =
        new ProviderInitCommand(
            "ATT-TMO-1",
            Money.positive(new BigDecimal("10000"), CurrencyCode.of("XAF")),
            PaymentMethod.CARD,
            "https://app.example/return",
            "payer@example.cm",
            null,
            "Payer",
            "CM",
            null,
            Map.of());

    ProviderSecretResolver timeoutSecretResolver =
        new ProviderSecretResolver() {
          @Override
          public String resolveApiSecretKey(
              String configurationReference, ProviderEnvironment environment) {
            return TEST_SECRET;
          }

          @Override
          public String resolveWebhookSecretHash(
              String configurationReference, ProviderEnvironment environment) {
            return TEST_WEBHOOK_HASH;
          }

          @Override
          public boolean hasRequiredSecrets(
              String configurationReference,
              ProviderEnvironment environment,
              ProviderAuthMechanism authMechanism) {
            return true;
          }
        };
    FlutterwaveProviderAdapter timeoutAdapter =
        new FlutterwaveProviderAdapter(
            new ObjectMapper(),
            timeoutSecretResolver,
            circuitBreakerRegistry.circuitBreaker("FLUTTERWAVE"),
            RetryRegistry.of(RetryConfig.custom().maxAttempts(1).build())
                .retry("FLUTTERWAVE-TIMEOUT-READ"),
            1000,
            400);

    ProviderInitResult first = timeoutAdapter.initiatePayment(config, command);
    ProviderInitResult second = timeoutAdapter.initiatePayment(config, command);
    ProviderInitResult third = timeoutAdapter.initiatePayment(config, command);

    assertThat(first.status()).isEqualTo(NormalizedTransactionStatus.UNCERTAIN);
    assertThat(first.error().category()).isEqualTo(ProviderErrorCategory.TIMEOUT);
    assertThat(first.error().safeMessage()).doesNotContain(TEST_SECRET);
    assertThat(second.status()).isEqualTo(NormalizedTransactionStatus.UNCERTAIN);
    assertThat(third.status()).isEqualTo(NormalizedTransactionStatus.UNCERTAIN);
    assertThat(third.error().category()).isEqualTo(ProviderErrorCategory.CIRCUIT_OPEN);

    DefaultPaymentProviderGatewayRegistry registry =
        new DefaultPaymentProviderGatewayRegistry(
            List.of(adapter, new SimulatedProviderGateway()), circuitBreakerRegistry);
    assertThat(registry.isOperational(ProviderCode.of("FLUTTERWAVE"))).isFalse();
    assertThat(registry.isOperational(ProviderCode.of("SIMULATED"))).isTrue();
  }

  @Test
  void shouldVerifyByIdWithRetryAndByReference() {
    AtomicInteger calls = new AtomicInteger();
    server.createContext(
        "/v3/transactions/987654/verify",
        exchange -> {
          if (calls.incrementAndGet() == 1) {
            respondJson(exchange, 503, "{\"status\":\"error\",\"message\":\"temp\"}");
            return;
          }
          respondJson(
              exchange,
              200,
              """
              {
                "status": "success",
                "message": "Transaction fetched successfully",
                "data": {
                  "id": 987654,
                  "tx_ref": "ATT-001",
                  "flw_ref": "FLW-REF-001",
                  "amount": 50000,
                  "charged_amount": 50000,
                  "app_fee": 750,
                  "currency": "XAF",
                  "status": "successful",
                  "processor_response": "Approved"
                }
              }
              """);
        });
    server.createContext(
        "/v3/transactions/verify_by_reference",
        exchange ->
            respondJson(
                exchange,
                200,
                """
                {
                  "status": "success",
                  "data": {
                    "id": 112233,
                    "tx_ref": "ATT-TIMEOUT-9",
                    "flw_ref": "FLW-REF-9",
                    "amount": 25000,
                    "currency": "XAF",
                    "status": "successful"
                  }
                }
                """));

    ProviderStatusResult byId =
        adapter.checkTransactionStatus(config, new ProviderStatusQuery("987654", "ATT-001"));
    assertThat(calls.get()).isEqualTo(2);
    assertThat(byId.status()).isEqualTo(NormalizedTransactionStatus.SUCCEEDED);
    assertThat(byId.confirmedAmount().amount()).isEqualByComparingTo("50000");
    assertThat(byId.providerFeeAmount().amount()).isEqualByComparingTo("750");

    ProviderStatusResult byRef =
        adapter.checkTransactionStatus(config, new ProviderStatusQuery(null, "ATT-TIMEOUT-9"));
    assertThat(byRef.status()).isEqualTo(NormalizedTransactionStatus.SUCCEEDED);
    assertThat(byRef.providerTransactionId()).isEqualTo("112233");
  }

  @Test
  void shouldInitiateRefundAndAuthenticateWebhooksInConstantTime() {
    server.createContext(
        "/v3/transactions/987654/refund",
        exchange ->
            respondJson(
                exchange,
                200,
                """
                {
                  "status": "success",
                  "message": "Refund initiated",
                  "data": { "id": 555666 }
                }
                """));

    ProviderRefundResult refund =
        adapter.initiateRefund(
            config,
            new ProviderRefundCommand(
                "987654",
                "RFD-1",
                Money.positive(new BigDecimal("20000"), CurrencyCode.of("XAF")),
                "partial refund"));
    assertThat(refund.status()).isEqualTo(NormalizedTransactionStatus.PENDING);
    assertThat(refund.providerRefundId()).isEqualTo("555666");

    String webhookBody =
        """
        {
          "event": "charge.completed",
          "data": {
            "id": 987654,
            "tx_ref": "ATT-001",
            "flw_ref": "FLW-REF-001",
            "amount": 50000,
            "currency": "XAF",
            "status": "successful"
          }
        }
        """;
    VerifiedProviderNotification badHash =
        adapter.verifyAndParseNotification(
            config, new RawProviderNotification(Map.of("verif-hash", "wrong"), webhookBody));
    assertThat(badHash.authenticated()).isFalse();

    VerifiedProviderNotification goodHash =
        adapter.verifyAndParseNotification(
            config,
            new RawProviderNotification(Map.of("verif-hash", TEST_WEBHOOK_HASH), webhookBody));
    assertThat(goodHash.authenticated()).isTrue();
    assertThat(goodHash.providerEventId()).isEqualTo("987654");
    assertThat(goodHash.internalReference()).isEqualTo("ATT-001");
    assertThat(goodHash.reportedStatus()).isEqualTo(NormalizedTransactionStatus.SUCCEEDED);
    assertThat(goodHash.reportedAmount().amount()).isEqualByComparingTo("50000");
  }

  private static void respondJson(HttpExchange exchange, int status, String json)
      throws IOException {
    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, bytes.length);
    try (OutputStream os = exchange.getResponseBody()) {
      os.write(bytes);
    }
  }
}
