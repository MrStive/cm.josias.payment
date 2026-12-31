package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import cm.josias.payment.e2e.HttpClient;
import io.cucumber.java8.En;
import java.time.Duration;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class PaymentRequestSteps implements En {

  private UUID lastCreatedRequestId;

  public PaymentRequestSteps(
      HttpClient httpClient, ObjectMapper objectMapper, JdbcClient jdbcClient) {
    Before(() -> lastCreatedRequestId = null);

    When("I call POST {string} with body {string}", httpClient::post);

    When(
        "I cancel the last created payment request with idempotency key {string} and body {string}",
        (String idempotencyKey, String body) -> {
          assertThat(lastCreatedRequestId).isNotNull();
          httpClient.postWithIdempotencyKey(
              "/payment-requests/" + lastCreatedRequestId + "/cancel", idempotencyKey, body);
        });

    When(
        "I fetch the last created payment request history",
        () -> {
          assertThat(lastCreatedRequestId).isNotNull();
          httpClient.get("/payment-requests/" + lastCreatedRequestId + "/history");
        });

    And(
        "I remember the created payment request id",
        () -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          lastCreatedRequestId = UUID.fromString(node.get("id").asString());
          httpClient.lastUpdatedId = lastCreatedRequestId;
        });

    And(
        "The payment request response has status {string} and applicationId {string}",
        (String expectedStatus, String expectedAppId) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
          assertThat(node.get("applicationId").asString()).isEqualTo(expectedAppId);
          assertThat(node.get("attempts").isArray()).isTrue();
        });

    And(
        "The replayed payment request id matches the remembered id",
        () -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(UUID.fromString(node.get("id").asString())).isEqualTo(lastCreatedRequestId);
        });

    And(
        "The payment request history contains transitions {string}",
        (String expectedStatusesCsv) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          var actual = new java.util.ArrayList<String>();
          array.forEach(item -> actual.add(item.get("newStatus").asString()));
          assertThat(actual).contains(expectedStatusesCsv.split("\\s*,\\s*"));
        });

    And(
        "After max {int} seconds, payment request {string} has status {string} and version"
            + " {long}",
        (Integer timeoutSeconds, String idRaw, String expectedStatus, Long expectedVersion) ->
            await()
                .atMost(Duration.ofSeconds(timeoutSeconds))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(
                    () -> {
                      var row =
                          jdbcClient
                              .sql(
                                  "SELECT c_status, c_version FROM t_payment_request WHERE c_id ="
                                      + " :id AND c_deleted = false")
                              .param("id", UUID.fromString(idRaw))
                              .query()
                              .singleRow();
                      assertThat(row.get("c_status")).isEqualTo(expectedStatus);
                      assertThat(((Number) row.get("c_version")).longValue())
                          .isEqualTo(expectedVersion);
                    }));
  }
}
