package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import cm.josias.payment.e2e.KafkaEventVerifier;
import io.cucumber.java8.En;
import java.time.Duration;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class TransactionSteps implements En {

  private UUID lastPaymentRequestId;
  private UUID lastTransactionId;

  public TransactionSteps(
      HttpClient httpClient, ObjectMapper objectMapper, KafkaEventVerifier kafkaEventVerifier) {
    Before(
        () -> {
          lastPaymentRequestId = null;
          lastTransactionId = null;
        });

    When(
        "I create a payment request with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          var res = httpClient.postWithIdempotencyKey("/payment-requests", idempotencyKey, body);
          if (res.statusCode() == 201) {
            lastPaymentRequestId =
                UUID.fromString(objectMapper.readTree(res.body()).get("id").asString());
          }
        });

    When(
        "I initiate a transaction for the remembered payment request with idempotency key"
            + " {string} and body {string}",
        (String idempotencyKey, String body) -> {
          assertThat(lastPaymentRequestId).isNotNull();
          var res =
              httpClient.postWithIdempotencyKey(
                  "/payment-requests/" + lastPaymentRequestId + "/transactions",
                  idempotencyKey,
                  body);
          if (res.statusCode() == 201) {
            lastTransactionId =
                UUID.fromString(objectMapper.readTree(res.body()).get("id").asString());
            httpClient.lastUpdatedId = lastTransactionId;
          }
        });

    When(
        "I verify the remembered transaction",
        () -> {
          assertThat(lastTransactionId).isNotNull();
          httpClient.post("/transactions/" + lastTransactionId + "/verify", "{}");
        });

    When(
        "I cancel the remembered transaction with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          assertThat(lastTransactionId).isNotNull();
          httpClient.postWithIdempotencyKey(
              "/transactions/" + lastTransactionId + "/cancel", idempotencyKey, body);
        });

    When(
        "I fetch the remembered transaction receipt",
        () -> httpClient.get("/transactions/" + lastTransactionId + "/receipt"));

    When(
        "I fetch the remembered transaction history",
        () -> httpClient.get("/transactions/" + lastTransactionId + "/history"));

    When(
        "I fetch the remembered transaction as another application",
        () -> httpClient.get("/transactions/" + lastTransactionId));

    When(
        "I fetch the remembered payment request",
        () -> httpClient.get("/payment-requests/" + lastPaymentRequestId));

    And(
        "The transaction response has status {string} and uncertain {string}",
        (String expectedStatus, String expectedUncertain) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
          assertThat(node.get("uncertain").asBoolean())
              .isEqualTo(Boolean.parseBoolean(expectedUncertain));
        });

    And(
        "The transaction response has a redirectUrl starting with {string}",
        (String prefix) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("redirectUrl").asString()).startsWith(prefix);
        });

    And(
        "The receipt response has status {string} and externalReference {string}",
        (String expectedStatus, String expectedExtRef) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
          assertThat(node.get("externalReference").asString()).isEqualTo(expectedExtRef);
        });

    And(
        "The transaction history contains transitions {string}",
        (String expectedCsv) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          var actual = new java.util.ArrayList<String>();
          array.forEach(item -> actual.add(item.get("newStatus").asString()));
          assertThat(actual).contains(expectedCsv.split("\\s*,\\s*"));
        });

    And(
        "The payment request has status {string} and {int} attempt\\(s)",
        (String expectedStatus, Integer expectedAttempts) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
          assertThat(node.get("attempts").size()).isEqualTo(expectedAttempts);
        });

    And(
        "After max {int} seconds, a {string} event is emitted on {string} for the remembered"
            + " transaction",
        (Integer timeoutSeconds, String eventType, String channel) -> {
          var captured =
              kafkaEventVerifier.awaitEvent(
                  channel, eventType, lastTransactionId, Duration.ofSeconds(timeoutSeconds));
          assertThat(captured.key()).isEqualTo(lastTransactionId.toString());
          assertThat(captured.json().get("payload").get("transactionId").asString())
              .isEqualTo(lastTransactionId.toString());
        });

    And(
        "The replayed transaction id matches the remembered transaction id",
        () -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(UUID.fromString(node.get("id").asString())).isEqualTo(lastTransactionId);
        });
  }
}
