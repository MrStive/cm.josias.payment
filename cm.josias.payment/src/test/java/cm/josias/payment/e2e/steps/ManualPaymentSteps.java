package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import cm.josias.payment.e2e.KafkaEventVerifier;
import io.cucumber.java8.En;
import java.time.Duration;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class ManualPaymentSteps implements En {

  private UUID lastManualPaymentId;

  public ManualPaymentSteps(
      HttpClient httpClient, ObjectMapper objectMapper, KafkaEventVerifier kafkaEventVerifier) {
    Before(() -> lastManualPaymentId = null);

    When(
        "I record a manual payment with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          var res = httpClient.postWithIdempotencyKey("/manual-payments", idempotencyKey, body);
          if (res.statusCode() == 201) {
            lastManualPaymentId =
                UUID.fromString(objectMapper.readTree(res.body()).get("id").asString());
            httpClient.lastUpdatedId = lastManualPaymentId;
          }
        });

    When(
        "I validate the remembered manual payment with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          assertThat(lastManualPaymentId).isNotNull();
          httpClient.postWithIdempotencyKey(
              "/manual-payments/" + lastManualPaymentId + "/validate", idempotencyKey, body);
        });

    When(
        "I reject the remembered manual payment with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          assertThat(lastManualPaymentId).isNotNull();
          httpClient.postWithIdempotencyKey(
              "/manual-payments/" + lastManualPaymentId + "/reject", idempotencyKey, body);
        });

    When(
        "I correct the remembered manual payment with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          assertThat(lastManualPaymentId).isNotNull();
          httpClient.postWithIdempotencyKey(
              "/manual-payments/" + lastManualPaymentId + "/correct", idempotencyKey, body);
        });

    When(
        "I cancel the remembered manual payment with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          assertThat(lastManualPaymentId).isNotNull();
          httpClient.postWithIdempotencyKey(
              "/manual-payments/" + lastManualPaymentId + "/cancel", idempotencyKey, body);
        });

    When(
        "I attach evidence to the remembered manual payment with body {string}",
        (String body) -> {
          assertThat(lastManualPaymentId).isNotNull();
          httpClient.post("/manual-payments/" + lastManualPaymentId + "/evidences", body);
        });

    When(
        "I fetch the remembered manual payment evidences",
        () -> httpClient.get("/manual-payments/" + lastManualPaymentId + "/evidences"));

    When(
        "I fetch the remembered manual payment corrections",
        () -> httpClient.get("/manual-payments/" + lastManualPaymentId + "/corrections"));

    When(
        "I fetch the remembered manual payment history",
        () -> httpClient.get("/manual-payments/" + lastManualPaymentId + "/history"));

    When(
        "I fetch the remembered manual payment receipt",
        () -> httpClient.get("/manual-payments/" + lastManualPaymentId + "/receipt"));

    When(
        "I fetch the remembered manual payment as another application",
        () -> httpClient.get("/manual-payments/" + lastManualPaymentId));

    And(
        "The manual payment response has status {string} and potentialDuplicate {string}",
        (String expectedStatus, String expectedDuplicate) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
          assertThat(node.get("potentialDuplicate").asBoolean())
              .isEqualTo(Boolean.parseBoolean(expectedDuplicate));
        });

    And(
        "The manual payment response has amount {int}",
        (Integer expectedAmount) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("amount").decimalValue())
              .isEqualByComparingTo(expectedAmount.toString());
        });

    And(
        "The replayed manual payment id matches the remembered manual payment id",
        () -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(UUID.fromString(node.get("id").asString())).isEqualTo(lastManualPaymentId);
        });

    And(
        "The evidences list has size {int}",
        (Integer expectedSize) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          assertThat(array.size()).isEqualTo(expectedSize);
        });

    And(
        "The corrections list contains previous amount {string} and new amount {string}",
        (String prevAmount, String newAmount) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          assertThat(array.size()).isGreaterThanOrEqualTo(1);
          JsonNode first = array.get(0);
          assertThat(first.get("previousValues").asString()).contains(prevAmount);
          assertThat(first.get("newValues").asString()).contains(newAmount);
        });

    And(
        "The manual payment receipt has status {string} and externalReference {string}",
        (String expectedStatus, String expectedExtRef) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
          assertThat(node.get("externalReference").asString()).isEqualTo(expectedExtRef);
        });

    And(
        "The manual payment history contains transitions {string}",
        (String expectedCsv) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          var actual = new java.util.ArrayList<String>();
          array.forEach(item -> actual.add(item.get("newStatus").asString()));
          assertThat(actual).contains(expectedCsv.split("\\s*,\\s*"));
        });

    And(
        "After max {int} seconds, a {string} event is emitted on {string} for the remembered"
            + " manual payment",
        (Integer timeoutSeconds, String eventType, String channel) -> {
          var captured =
              kafkaEventVerifier.awaitEvent(
                  channel, eventType, lastManualPaymentId, Duration.ofSeconds(timeoutSeconds));
          assertThat(captured.key()).isEqualTo(lastManualPaymentId.toString());
          assertThat(captured.json().get("payload").get("manualPaymentId").asString())
              .isEqualTo(lastManualPaymentId.toString());
        });
  }
}
