package cm.josias.payment.adapter.outbound.provider.flutterwave;

import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.ChargeResponse;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.CreateRefundRequest;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.FrancophoneMobileMoneyRequest;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.GenericApiResponse;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.StandardPaymentRequest;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.StandardPaymentRequestCustomer;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.StandardPaymentRequestSubaccountsInner;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.StandardPaymentResponse;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.SubaccountCreateRequest;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.SubaccountResponse;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.TransactionData;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.TransactionListResponse;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.TransactionVerifyResponse;
import cm.josias.generated.payment.adapter.outbound.provider.flutterwave.WebhookEventPayload;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderErrorCategory;
import cm.josias.payment.application.outbound.provider.ProviderInitCommand;
import cm.josias.payment.application.outbound.provider.ProviderInitResult;
import cm.josias.payment.application.outbound.provider.ProviderNormalizedError;
import cm.josias.payment.application.outbound.provider.ProviderRefundCommand;
import cm.josias.payment.application.outbound.provider.ProviderRefundResult;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.outbound.provider.ProviderStatementQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.outbound.provider.ProviderSubaccountCommand;
import cm.josias.payment.application.outbound.provider.ProviderSubaccountResult;
import cm.josias.payment.application.outbound.provider.RawProviderNotification;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.io.InterruptedIOException;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Independent Flutterwave API v3 connector (CM/XAF profile, ADR-0005). Uses generated DTOs from
 * {@code specs/openapi/outbound/flutterwave-v3.yaml}, bounded timeouts, Resilience4j circuit
 * breaker, read-only retries, constant-time {@code verif-hash} verification, and secret-free error
 * normalization.
 */
public class FlutterwaveProviderAdapter implements PaymentProviderGateway {

  public static final String PROVIDER_CODE = "FLUTTERWAVE";
  private static final String DEFAULT_REDIRECT_URL = "https://localhost/payments/callback";
  private static final String DEFAULT_PAYER_EMAIL = "noreply@payment.local";

  private final RestClient restClient;
  private final ObjectMapper objectMapper;
  private final ProviderSecretResolver secretResolver;
  private final CircuitBreaker circuitBreaker;
  private final Retry readRetry;

  public FlutterwaveProviderAdapter(
      ObjectMapper objectMapper,
      ProviderSecretResolver secretResolver,
      CircuitBreaker circuitBreaker,
      Retry readRetry,
      int connectTimeoutMs,
      int readTimeoutMs) {
    HttpClient httpClient =
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofMillis(connectTimeoutMs))
            .build();
    JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
    requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
    this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    this.objectMapper = objectMapper;
    this.secretResolver = secretResolver;
    this.circuitBreaker = circuitBreaker;
    this.readRetry = readRetry;
  }

  @Override
  public String supportedProviderCode() {
    return PROVIDER_CODE;
  }

  @Override
  public ProviderInitResult initiatePayment(
      ProviderConnectionConfig config, ProviderInitCommand command) {
    String secretKey = resolveSecretKey(config);
    if (secretKey == null) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.FAILED,
          null,
          null,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.CONFIGURATION_ERROR,
              "FLW_SECRET_MISSING",
              "Flutterwave API secret is not configured",
              false));
    }

    try {
      Supplier<ProviderInitResult> call =
          useDirectMobileMoney(command)
              ? () -> initiateFrancophoneMobileMoney(config, secretKey, command)
              : () -> initiateStandardCheckout(config, secretKey, command);
      return circuitBreaker.executeSupplier(call);
    } catch (CallNotPermittedException ex) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.UNCERTAIN,
          null,
          null,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.CIRCUIT_OPEN,
              "FLW_CIRCUIT_OPEN",
              "Flutterwave circuit breaker is open",
              true));
    } catch (RestClientResponseException ex) {
      return mapInitHttpError(ex, secretKey);
    } catch (ResourceAccessException ex) {
      return uncertainNetworkInitResult(ex, secretKey);
    } catch (RuntimeException ex) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.UNCERTAIN, null, null, null, networkError(ex, secretKey));
    }
  }

  @Override
  public ProviderStatusResult checkTransactionStatus(
      ProviderConnectionConfig config, ProviderStatusQuery query) {
    String secretKey = resolveSecretKey(config);
    if (secretKey == null) {
      return errorStatusResult(
          query,
          new ProviderNormalizedError(
              ProviderErrorCategory.CONFIGURATION_ERROR,
              "FLW_SECRET_MISSING",
              "Flutterwave API secret is not configured",
              false));
    }

    URI uri = buildVerifyUri(config.baseUrl(), query);
    Supplier<ProviderStatusResult> decorated =
        CircuitBreaker.decorateSupplier(
            circuitBreaker,
            Retry.decorateSupplier(readRetry, () -> executeVerifyGet(uri, secretKey, query)));
    try {
      return decorated.get();
    } catch (CallNotPermittedException ex) {
      return errorStatusResult(
          query,
          new ProviderNormalizedError(
              ProviderErrorCategory.CIRCUIT_OPEN,
              "FLW_CIRCUIT_OPEN",
              "Flutterwave circuit breaker is open",
              true));
    } catch (RestClientResponseException ex) {
      return mapStatusHttpError(query, ex, secretKey);
    } catch (ResourceAccessException ex) {
      return errorStatusResult(query, networkError(ex, secretKey));
    } catch (RuntimeException ex) {
      return errorStatusResult(query, networkError(ex, secretKey));
    }
  }

  @Override
  public ProviderRefundResult initiateRefund(
      ProviderConnectionConfig config, ProviderRefundCommand command) {
    String secretKey = resolveSecretKey(config);
    if (secretKey == null) {
      return new ProviderRefundResult(
          NormalizedTransactionStatus.FAILED,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.CONFIGURATION_ERROR,
              "FLW_SECRET_MISSING",
              "Flutterwave API secret is not configured",
              false));
    }

    CreateRefundRequest payload = new CreateRefundRequest();
    if (command.amount() != null) {
      payload.setAmount(command.amount().amount());
    }
    if (command.reason() != null && !command.reason().isBlank()) {
      payload.setComments(command.reason());
    }

    URI uri =
        UriComponentsBuilder.fromUriString(config.baseUrl())
            .path("/v3/transactions/{id}/refund")
            .buildAndExpand(command.providerTransactionId())
            .toUri();
    try {
      GenericApiResponse response =
          circuitBreaker.executeSupplier(
              () ->
                  restClient
                      .post()
                      .uri(uri)
                      .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                      .contentType(MediaType.APPLICATION_JSON)
                      .body(payload)
                      .retrieve()
                      .body(GenericApiResponse.class));
      if (response == null || !"success".equalsIgnoreCase(response.getStatus())) {
        return new ProviderRefundResult(
            NormalizedTransactionStatus.FAILED,
            null,
            new ProviderNormalizedError(
                ProviderErrorCategory.REJECTED_BY_PROVIDER,
                "FLW_REFUND_REJECTED",
                sanitize(response == null ? "empty response" : response.getMessage(), secretKey),
                false));
      }
      String refundId = null;
      if (response.getData() != null && response.getData().get("id") != null) {
        refundId = String.valueOf(response.getData().get("id"));
      }
      return new ProviderRefundResult(NormalizedTransactionStatus.PENDING, refundId, null);
    } catch (CallNotPermittedException ex) {
      return new ProviderRefundResult(
          NormalizedTransactionStatus.UNCERTAIN,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.CIRCUIT_OPEN,
              "FLW_CIRCUIT_OPEN",
              "Flutterwave circuit breaker is open",
              true));
    } catch (RestClientResponseException ex) {
      return mapRefundHttpError(ex, secretKey);
    } catch (ResourceAccessException ex) {
      return new ProviderRefundResult(
          NormalizedTransactionStatus.UNCERTAIN, null, networkError(ex, secretKey));
    } catch (RuntimeException ex) {
      return new ProviderRefundResult(
          NormalizedTransactionStatus.UNCERTAIN, null, networkError(ex, secretKey));
    }
  }

  @Override
  public VerifiedProviderNotification verifyAndParseNotification(
      ProviderConnectionConfig config, RawProviderNotification notification) {
    String providedHash = notification.headersLowercase().get("verif-hash");
    if (providedHash == null || providedHash.isBlank()) {
      return VerifiedProviderNotification.unauthenticated("missing verif-hash header");
    }
    String expectedHash;
    try {
      expectedHash =
          secretResolver.resolveWebhookSecretHash(
              config.configurationReference(), config.environment());
    } catch (RuntimeException ex) {
      return VerifiedProviderNotification.unauthenticated("webhook secret not configured");
    }
    boolean matched =
        MessageDigest.isEqual(
            providedHash.getBytes(StandardCharsets.UTF_8),
            expectedHash.getBytes(StandardCharsets.UTF_8));
    if (!matched) {
      return VerifiedProviderNotification.unauthenticated("invalid verif-hash signature");
    }

    try {
      WebhookEventPayload payload =
          objectMapper.readValue(notification.rawBody(), WebhookEventPayload.class);
      TransactionData data = payload == null ? null : payload.getData();
      if (data == null) {
        return new VerifiedProviderNotification(
            true,
            payload == null ? null : payload.getEvent(),
            null,
            null,
            null,
            null,
            NormalizedTransactionStatus.UNCERTAIN,
            null,
            "missing webhook data");
      }
      Money reportedAmount = toMoneyOrNull(data.getAmount(), data.getCurrency());
      String eventId = data.getId() == null ? null : String.valueOf(data.getId());
      return new VerifiedProviderNotification(
          true,
          payload.getEvent(),
          eventId,
          eventId,
          data.getFlwRef(),
          data.getTxRef(),
          mapStatus(data.getStatus()),
          reportedAmount,
          null);
    } catch (JacksonException ex) {
      return new VerifiedProviderNotification(
          true,
          null,
          null,
          null,
          null,
          null,
          NormalizedTransactionStatus.UNCERTAIN,
          null,
          "unreadable webhook payload");
    }
  }

  @Override
  public ProviderSubaccountResult createSubaccount(
      ProviderConnectionConfig config, ProviderSubaccountCommand command) {
    String secretKey = resolveSecretKey(config);
    if (secretKey == null) {
      return new ProviderSubaccountResult(
          false,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.CONFIGURATION_ERROR,
              "FLW_SECRET_MISSING",
              "Flutterwave API secret is not configured",
              false));
    }
    SubaccountCreateRequest request =
        new SubaccountCreateRequest()
            .accountBank(command.accountBank())
            .accountNumber(command.accountNumber())
            .businessName(command.businessName())
            .businessEmail(command.businessEmail())
            .businessMobile(command.businessMobile())
            .country(command.country())
            .splitType(
                SubaccountCreateRequest.SplitTypeEnum.fromValue(
                    command.splitType().toLowerCase(Locale.ROOT)))
            .splitValue(command.splitValue());
    URI uri =
        UriComponentsBuilder.fromUriString(config.baseUrl())
            .path("/v3/subaccounts")
            .build()
            .toUri();
    try {
      SubaccountResponse response =
          circuitBreaker.executeSupplier(
              () ->
                  restClient
                      .post()
                      .uri(uri)
                      .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                      .contentType(MediaType.APPLICATION_JSON)
                      .body(request)
                      .retrieve()
                      .body(SubaccountResponse.class));
      if (response != null
          && "success".equalsIgnoreCase(response.getStatus())
          && response.getData() != null
          && response.getData().getSubaccountId() != null) {
        return new ProviderSubaccountResult(true, response.getData().getSubaccountId(), null);
      }
      return new ProviderSubaccountResult(
          false,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.REJECTED_BY_PROVIDER,
              "FLW_SUBACCOUNT_REJECTED",
              sanitize(response == null ? "empty response" : response.getMessage(), secretKey),
              false));
    } catch (RestClientResponseException ex) {
      return new ProviderSubaccountResult(
          false,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.REJECTED_BY_PROVIDER,
              "FLW_HTTP_" + ex.getStatusCode().value(),
              sanitize(ex.getMessage(), secretKey),
              ex.getStatusCode().is5xxServerError()));
    }
  }

  @Override
  public List<ProviderStatusResult> listTransactions(
      ProviderConnectionConfig config, ProviderStatementQuery query) {
    String secretKey = resolveSecretKey(config);
    if (secretKey == null) {
      return List.of();
    }
    UriComponentsBuilder builder =
        UriComponentsBuilder.fromUriString(config.baseUrl())
            .path("/v3/transactions")
            .queryParam("from", query.from())
            .queryParam("to", query.to())
            .queryParam("page", Math.max(1, query.page()));
    if (query.currency() != null) {
      builder.queryParam("currency", query.currency().value());
    }
    if (query.status() != null) {
      builder.queryParam("status", mapOutgoingStatus(query.status()));
    }
    URI uri = builder.build().toUri();
    TransactionListResponse response =
        CircuitBreaker.decorateSupplier(
                circuitBreaker,
                Retry.decorateSupplier(
                    readRetry,
                    () ->
                        restClient
                            .get()
                            .uri(uri)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
                            .retrieve()
                            .body(TransactionListResponse.class)))
            .get();
    if (response == null || response.getData() == null) {
      return List.of();
    }
    return response.getData().stream().map(FlutterwaveProviderAdapter::toStatusResult).toList();
  }

  private ProviderInitResult initiateFrancophoneMobileMoney(
      ProviderConnectionConfig config, String secretKey, ProviderInitCommand command) {
    FrancophoneMobileMoneyRequest request =
        new FrancophoneMobileMoneyRequest()
            .amount(command.amount().amount().intValueExact())
            .currency(
                FrancophoneMobileMoneyRequest.CurrencyEnum.fromValue(
                    command.amount().currency().value()))
            .phoneNumber(command.payerPhoneNumber())
            .email(
                command.payerEmail() == null || command.payerEmail().isBlank()
                    ? DEFAULT_PAYER_EMAIL
                    : command.payerEmail())
            .txRef(command.internalReference())
            .country(
                FrancophoneMobileMoneyRequest.CountryEnum.fromValue(
                    command.countryCode() == null || command.countryCode().isBlank()
                        ? "CM"
                        : command.countryCode().toUpperCase(Locale.ROOT)))
            .network(
                command.paymentMethod() == PaymentMethod.ORANGE_MONEY
                    ? FrancophoneMobileMoneyRequest.NetworkEnum.ORANGEMONEY
                    : FrancophoneMobileMoneyRequest.NetworkEnum.MTN)
            .fullname(command.payerName());
    if (command.redirectUrl() != null && !command.redirectUrl().isBlank()) {
      request.setRedirectUrl(URI.create(command.redirectUrl()));
    }
    if (!command.opaqueMetadata().isEmpty()) {
      request.setMeta(new HashMap<>(command.opaqueMetadata()));
    }

    URI uri =
        UriComponentsBuilder.fromUriString(config.baseUrl())
            .path("/v3/charges")
            .queryParam("type", "mobile_money_franco")
            .build()
            .toUri();
    ChargeResponse response =
        restClient
            .post()
            .uri(uri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
            .contentType(MediaType.APPLICATION_JSON)
            .body(request)
            .retrieve()
            .body(ChargeResponse.class);
    if (response == null || !"success".equalsIgnoreCase(response.getStatus())) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.FAILED,
          null,
          null,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.REJECTED_BY_PROVIDER,
              "FLW_CHARGE_REJECTED",
              sanitize(response == null ? "empty response" : response.getMessage(), secretKey),
              false));
    }
    TransactionData data = response.getData();
    String txId = data != null && data.getId() != null ? String.valueOf(data.getId()) : null;
    String flwRef = data != null ? data.getFlwRef() : null;
    String redirectUrl = null;
    if (response.getMeta() != null
        && response.getMeta().getAuthorization() != null
        && response.getMeta().getAuthorization().getRedirect() != null) {
      redirectUrl = response.getMeta().getAuthorization().getRedirect().toString();
    }
    // Initialization response NEVER confirms SUCCEEDED directly — always PENDING unless failed.
    NormalizedTransactionStatus initStatus =
        data != null && data.getStatus() == TransactionData.StatusEnum.FAILED
            ? NormalizedTransactionStatus.FAILED
            : NormalizedTransactionStatus.PENDING;
    return new ProviderInitResult(initStatus, txId, flwRef, redirectUrl, null);
  }

  private ProviderInitResult initiateStandardCheckout(
      ProviderConnectionConfig config, String secretKey, ProviderInitCommand command) {
    StandardPaymentRequest request =
        new StandardPaymentRequest()
            .txRef(command.internalReference())
            .amount(command.amount().amount().intValueExact())
            .currency(
                StandardPaymentRequest.CurrencyEnum.fromValue(command.amount().currency().value()))
            .redirectUrl(
                URI.create(
                    command.redirectUrl() == null || command.redirectUrl().isBlank()
                        ? DEFAULT_REDIRECT_URL
                        : command.redirectUrl()))
            .paymentOptions(paymentOptionsFor(command.paymentMethod()))
            .customer(
                new StandardPaymentRequestCustomer()
                    .email(
                        command.payerEmail() == null || command.payerEmail().isBlank()
                            ? DEFAULT_PAYER_EMAIL
                            : command.payerEmail())
                    .phonenumber(command.payerPhoneNumber())
                    .name(command.payerName()));
    if (command.subaccountId() != null && !command.subaccountId().isBlank()) {
      request.setSubaccounts(
          List.of(new StandardPaymentRequestSubaccountsInner().id(command.subaccountId())));
    }
    if (!command.opaqueMetadata().isEmpty()) {
      request.setMeta(new HashMap<>(command.opaqueMetadata()));
    }

    URI uri =
        UriComponentsBuilder.fromUriString(config.baseUrl()).path("/v3/payments").build().toUri();
    StandardPaymentResponse response =
        restClient
            .post()
            .uri(uri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
            .contentType(MediaType.APPLICATION_JSON)
            .body(request)
            .retrieve()
            .body(StandardPaymentResponse.class);
    if (response == null
        || !"success".equalsIgnoreCase(response.getStatus())
        || response.getData() == null
        || response.getData().getLink() == null) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.FAILED,
          null,
          null,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.REJECTED_BY_PROVIDER,
              "FLW_CHECKOUT_REJECTED",
              sanitize(response == null ? "empty response" : response.getMessage(), secretKey),
              false));
    }
    return new ProviderInitResult(
        NormalizedTransactionStatus.PENDING,
        null,
        null,
        response.getData().getLink().toString(),
        null);
  }

  private ProviderStatusResult executeVerifyGet(
      URI uri, String secretKey, ProviderStatusQuery query) {
    TransactionVerifyResponse response =
        restClient
            .get()
            .uri(uri)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + secretKey)
            .retrieve()
            .body(TransactionVerifyResponse.class);
    if (response == null || response.getData() == null) {
      return errorStatusResult(
          query,
          new ProviderNormalizedError(
              ProviderErrorCategory.NOT_FOUND,
              "FLW_TX_NOT_FOUND",
              "Transaction not found in Flutterwave response",
              false));
    }
    return toStatusResult(response.getData());
  }

  private static ProviderStatusResult toStatusResult(TransactionData data) {
    Money confirmedAmount = toMoneyOrNull(data.getAmount(), data.getCurrency());
    Money chargedAmount = toMoneyOrNull(data.getChargedAmount(), data.getCurrency());
    BigDecimal rawFee = data.getAppFee() != null ? data.getAppFee() : data.getMerchantFee();
    Money feeAmount = toMoneyOrNull(rawFee, data.getCurrency());
    Instant createdAt =
        data.getCreatedAt() == null ? null : data.getCreatedAt().toInstant(ZoneOffset.UTC);
    return new ProviderStatusResult(
        mapStatus(data.getStatus()),
        data.getId() == null ? null : String.valueOf(data.getId()),
        data.getFlwRef(),
        data.getTxRef(),
        confirmedAmount,
        chargedAmount,
        feeAmount,
        data.getProcessorResponse(),
        createdAt,
        null);
  }

  private static URI buildVerifyUri(String baseUrl, ProviderStatusQuery query) {
    if (query.providerTransactionId() != null
        && query.providerTransactionId().matches("^[0-9]+$")) {
      return UriComponentsBuilder.fromUriString(baseUrl)
          .path("/v3/transactions/{id}/verify")
          .buildAndExpand(query.providerTransactionId())
          .toUri();
    }
    return UriComponentsBuilder.fromUriString(baseUrl)
        .path("/v3/transactions/verify_by_reference")
        .queryParam("tx_ref", query.internalReference())
        .build()
        .toUri();
  }

  private static boolean useDirectMobileMoney(ProviderInitCommand command) {
    boolean isMoMo =
        command.paymentMethod() == PaymentMethod.ORANGE_MONEY
            || command.paymentMethod() == PaymentMethod.MTN_MOMO;
    return isMoMo && command.payerPhoneNumber() != null && !command.payerPhoneNumber().isBlank();
  }

  private static String paymentOptionsFor(PaymentMethod method) {
    return switch (method) {
      case CARD -> "card";
      case ORANGE_MONEY, MTN_MOMO -> "mobilemoneyfranc";
      default -> "mobilemoneyfranc,card";
    };
  }

  private static NormalizedTransactionStatus mapStatus(
      TransactionData.@Nullable StatusEnum status) {
    if (status == null) {
      return NormalizedTransactionStatus.UNCERTAIN;
    }
    return switch (status) {
      case SUCCESSFUL -> NormalizedTransactionStatus.SUCCEEDED;
      case FAILED -> NormalizedTransactionStatus.FAILED;
      case PENDING -> NormalizedTransactionStatus.PENDING;
    };
  }

  private static String mapOutgoingStatus(NormalizedTransactionStatus status) {
    return switch (status) {
      case SUCCEEDED -> "successful";
      case FAILED -> "failed";
      default -> "pending";
    };
  }

  @Nullable
  private static Money toMoneyOrNull(@Nullable BigDecimal amount, @Nullable String currency) {
    if (amount == null || currency == null || currency.isBlank()) {
      return null;
    }
    return Money.nonNegative(amount, CurrencyCode.of(currency));
  }

  @Nullable
  private String resolveSecretKey(ProviderConnectionConfig config) {
    try {
      return secretResolver.resolveApiSecretKey(
          config.configurationReference(), config.environment());
    } catch (RuntimeException ex) {
      return null;
    }
  }

  private ProviderInitResult mapInitHttpError(RestClientResponseException ex, String secretKey) {
    int status = ex.getStatusCode().value();
    if (ex.getStatusCode().is5xxServerError()) {
      return new ProviderInitResult(
          NormalizedTransactionStatus.UNCERTAIN,
          null,
          null,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.PROVIDER_UNAVAILABLE,
              "FLW_HTTP_" + status,
              sanitize("Flutterwave temporary error " + status, secretKey),
              true));
    }
    ProviderErrorCategory category =
        (status == 401 || status == 403)
            ? ProviderErrorCategory.AUTHENTICATION_ERROR
            : ProviderErrorCategory.INVALID_REQUEST;
    return new ProviderInitResult(
        NormalizedTransactionStatus.FAILED,
        null,
        null,
        null,
        new ProviderNormalizedError(
            category,
            "FLW_HTTP_" + status,
            sanitize("Flutterwave rejected request with HTTP " + status, secretKey),
            false));
  }

  private ProviderStatusResult mapStatusHttpError(
      ProviderStatusQuery query, RestClientResponseException ex, String secretKey) {
    int status = ex.getStatusCode().value();
    ProviderErrorCategory category;
    boolean retryable;
    if (status == 404) {
      category = ProviderErrorCategory.NOT_FOUND;
      retryable = false;
    } else if (status == 401 || status == 403) {
      category = ProviderErrorCategory.AUTHENTICATION_ERROR;
      retryable = false;
    } else if (ex.getStatusCode().is5xxServerError()) {
      category = ProviderErrorCategory.PROVIDER_UNAVAILABLE;
      retryable = true;
    } else {
      category = ProviderErrorCategory.INVALID_REQUEST;
      retryable = false;
    }
    return errorStatusResult(
        query,
        new ProviderNormalizedError(
            category,
            "FLW_HTTP_" + status,
            sanitize("Flutterwave verify returned HTTP " + status, secretKey),
            retryable));
  }

  private ProviderRefundResult mapRefundHttpError(
      RestClientResponseException ex, String secretKey) {
    int status = ex.getStatusCode().value();
    if (ex.getStatusCode().is5xxServerError()) {
      return new ProviderRefundResult(
          NormalizedTransactionStatus.UNCERTAIN,
          null,
          new ProviderNormalizedError(
              ProviderErrorCategory.PROVIDER_UNAVAILABLE,
              "FLW_HTTP_" + status,
              sanitize("Flutterwave refund temporary error " + status, secretKey),
              true));
    }
    ProviderErrorCategory category =
        (status == 401 || status == 403)
            ? ProviderErrorCategory.AUTHENTICATION_ERROR
            : ProviderErrorCategory.REJECTED_BY_PROVIDER;
    return new ProviderRefundResult(
        NormalizedTransactionStatus.FAILED,
        null,
        new ProviderNormalizedError(
            category,
            "FLW_HTTP_" + status,
            sanitize("Flutterwave rejected refund with HTTP " + status, secretKey),
            false));
  }

  private static ProviderInitResult uncertainNetworkInitResult(
      ResourceAccessException ex, String secretKey) {
    return new ProviderInitResult(
        NormalizedTransactionStatus.UNCERTAIN, null, null, null, networkError(ex, secretKey));
  }

  private static ProviderNormalizedError networkError(Throwable ex, String secretKey) {
    boolean isTimeout = hasTimeoutCause(ex);
    return new ProviderNormalizedError(
        isTimeout ? ProviderErrorCategory.TIMEOUT : ProviderErrorCategory.PROVIDER_UNAVAILABLE,
        isTimeout ? "FLW_TIMEOUT" : "FLW_NETWORK_ERROR",
        sanitize(
            isTimeout ? "Flutterwave request timed out" : "Flutterwave unreachable", secretKey),
        true);
  }

  private static boolean hasTimeoutCause(Throwable throwable) {
    Throwable current = throwable;
    while (current != null) {
      if (current instanceof SocketTimeoutException
          || current instanceof HttpTimeoutException
          || current instanceof TimeoutException
          || current instanceof InterruptedIOException) {
        return true;
      }
      String message = current.getMessage();
      if (message != null) {
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("timed out") || lower.contains("timeout")) {
          return true;
        }
      }
      current = current.getCause();
    }
    return false;
  }

  private static ProviderStatusResult errorStatusResult(
      ProviderStatusQuery query, ProviderNormalizedError error) {
    return new ProviderStatusResult(
        NormalizedTransactionStatus.UNCERTAIN,
        query.providerTransactionId(),
        null,
        query.internalReference(),
        null,
        null,
        null,
        null,
        null,
        error);
  }

  private static String sanitize(@Nullable String message, @Nullable String secretKey) {
    if (message == null || message.isBlank()) {
      return "Flutterwave error";
    }
    String safe = message;
    if (secretKey != null && !secretKey.isBlank()) {
      safe = safe.replace(secretKey, "[REDACTED]");
    }
    return safe.length() > 300 ? safe.substring(0, 300) : safe;
  }
}
