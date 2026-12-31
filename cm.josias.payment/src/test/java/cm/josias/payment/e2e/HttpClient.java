package cm.josias.payment.e2e;

import static io.cucumber.spring.CucumberTestContext.SCOPE_CUCUMBER_GLUE;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Scope;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Scope(SCOPE_CUCUMBER_GLUE)
public class HttpClient {

  private final ObjectMapper objectMapper;
  private RestClient restClient;
  private String bearerToken;
  private String requestId;
  private LastRequestResponse lastResponse;
  public UUID lastUpdatedId;

  public HttpClient(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public void initPort(int port) {
    this.restClient = RestClient.builder().baseUrl("http://localhost:" + port).build();
  }

  public void reset() {
    this.bearerToken = null;
    this.requestId = null;
    this.lastResponse = null;
    this.lastUpdatedId = null;
  }

  public void authenticateAs(String userId, String commaSeparatedScopes) {
    this.bearerToken = JwtTokenFactory.tokenWithScopes(userId, parseScopes(commaSeparatedScopes));
  }

  public void authenticateAsApplication(
      String applicationId, String userId, String commaSeparatedScopes) {
    this.bearerToken =
        JwtTokenFactory.tokenForApplication(
            applicationId, userId, parseScopes(commaSeparatedScopes));
  }

  public void authenticateViaAzp(String azp, String userId, String commaSeparatedScopes) {
    this.bearerToken =
        JwtTokenFactory.tokenWithAzpOnly(azp, userId, parseScopes(commaSeparatedScopes));
  }

  private static String[] parseScopes(String commaSeparatedScopes) {
    return commaSeparatedScopes == null || commaSeparatedScopes.isBlank()
        ? new String[0]
        : Arrays.stream(commaSeparatedScopes.split("[,\\s]+"))
            .filter(scope -> !scope.isBlank())
            .toArray(String[]::new);
  }

  public void unauthenticated() {
    this.bearerToken = null;
  }

  public void authenticateWithSpecialToken(String tokenKind) {
    this.bearerToken =
        switch (tokenKind) {
          case "expired" -> JwtTokenFactory.expiredToken("e2e-test-user", "payment:request:read");
          case "wrong-issuer" ->
              JwtTokenFactory.tokenWithWrongIssuer("e2e-test-user", "payment:request:read");
          case "wrong-audience" ->
              JwtTokenFactory.tokenWithWrongAudience("e2e-test-user", "payment:request:read");
          case "invalid-signature" ->
              JwtTokenFactory.invalidSignatureToken("e2e-test-user", "payment:request:read");
          default -> throw new IllegalArgumentException("Unsupported token kind: " + tokenKind);
        };
  }

  public void setRequestId(String requestId) {
    this.requestId = requestId;
  }

  public LastRequestResponse getLastResponse() {
    return lastResponse;
  }

  public HttpResponse post(String path, String jsonBody) {
    return execute(HttpMethod.POST, path, jsonBody, null);
  }

  public HttpResponse postWithIdempotencyKey(String path, String idempotencyKey, String jsonBody) {
    return execute(HttpMethod.POST, path, jsonBody, idempotencyKey, Map.of());
  }

  public HttpResponse postWebhook(String path, Map<String, String> headers, String jsonBody) {
    return execute(HttpMethod.POST, path, jsonBody, null, headers);
  }

  public HttpResponse put(String path, String jsonBody) {
    return execute(HttpMethod.PUT, path, jsonBody, null);
  }

  public HttpResponse patch(String path, String jsonBody) {
    return execute(HttpMethod.PATCH, path, jsonBody, null);
  }

  public HttpResponse delete(String path) {
    return execute(HttpMethod.DELETE, path, null, null);
  }

  public HttpResponse get(String path) {
    return execute(HttpMethod.GET, path, null, null);
  }

  private HttpResponse execute(
      HttpMethod method, String path, String jsonBody, String idempotencyKey) {
    return execute(method, path, jsonBody, idempotencyKey, Map.of());
  }

  private HttpResponse execute(
      HttpMethod method,
      String path,
      String jsonBody,
      String idempotencyKey,
      Map<String, String> extraHeaders) {
    var spec = restClient.method(method).uri(path);
    if (bearerToken != null && !bearerToken.isBlank()) {
      spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
    }
    if (requestId != null && !requestId.isBlank()) {
      spec = spec.header("X-Request-Id", requestId);
    }
    if (idempotencyKey != null && !idempotencyKey.isBlank()) {
      spec = spec.header("Idempotency-Key", idempotencyKey);
    }
    for (var entry : extraHeaders.entrySet()) {
      spec = spec.header(entry.getKey(), entry.getValue());
    }
    if (jsonBody != null) {
      spec = spec.contentType(MediaType.APPLICATION_JSON).body(jsonBody);
    }
    HttpResponse response =
        spec.exchange(
            (request, clientResponse) -> {
              byte[] bytes = clientResponse.getBody().readAllBytes();
              return new HttpResponse(
                  clientResponse.getStatusCode().value(),
                  new String(bytes, StandardCharsets.UTF_8));
            });
    this.lastResponse = toLastRequestResponse(response);
    return response;
  }

  private LastRequestResponse toLastRequestResponse(HttpResponse response) {
    String errorCode = "";
    String path = "";
    String traceId = "";
    if (response.body() != null && response.body().trim().startsWith("{")) {
      try {
        JsonNode json = objectMapper.readTree(response.body());
        if (json.hasNonNull("code")) {
          errorCode = json.get("code").asString();
        }
        if (json.hasNonNull("path")) {
          path = json.get("path").asString();
        }
        if (json.hasNonNull("traceId")) {
          traceId = json.get("traceId").asString();
        }
      } catch (RuntimeException ignored) {
        // Keep raw body when response is not JSON.
      }
    }
    return new LastRequestResponse(
        HttpStatus.valueOf(response.statusCode()), errorCode, path, traceId, response.body());
  }

  public record HttpResponse(int statusCode, String body) {}

  public record LastRequestResponse(
      HttpStatus status, String errorCode, String path, String traceId, String rawBody) {}
}
