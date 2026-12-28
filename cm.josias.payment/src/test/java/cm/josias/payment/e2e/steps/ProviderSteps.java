package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import io.cucumber.java8.En;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class ProviderSteps implements En {

  public ProviderSteps(
      HttpClient httpClient, ObjectMapper objectMapper, JdbcTemplate jdbcTemplate) {
    AtomicReference<String> lastRegisteredProviderId = new AtomicReference<>();

    When(
        "I call POST {string} with idempotency key {string} and body {string}",
        (String path, String idempotencyKey, String body) -> {
          var response = httpClient.postWithIdempotencyKey(path, idempotencyKey, body);
          if (response.statusCode() == 201) {
            JsonNode json = objectMapper.readTree(response.body());
            if (json.hasNonNull("id")) {
              lastRegisteredProviderId.set(json.get("id").asString());
            }
          }
        });

    When("I call PATCH {string} with body {string}", httpClient::patch);

    And(
        "The available payment methods contain {string} for provider {string} without secret"
            + " fields",
        (String expectedMethodsCsv, String providerCode) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          List<String> methods = new ArrayList<>();
          for (JsonNode item : array) {
            assertThat(item.has("configurationReference")).isFalse();
            assertThat(item.has("baseUrl")).isFalse();
            assertThat(item.has("apiSecretKey")).isFalse();
            if (providerCode.equals(item.get("providerCode").asString())) {
              methods.add(item.get("paymentMethod").asString());
            }
          }
          List<String> expected = List.of(expectedMethodsCsv.split("\\s*,\\s*"));
          assertThat(methods).containsExactlyInAnyOrderElementsOf(expected);
        });

    And(
        "The available payment methods do not contain provider {string}",
        (String providerCode) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          for (JsonNode item : array) {
            assertThat(item.get("providerCode").asString()).isNotEqualTo(providerCode);
          }
        });

    And(
        "The replayed provider id matches the last registered provider id and only {int} active row"
            + " exists for code {string}",
        (Integer expectedCount, String code) -> {
          JsonNode json = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(json.get("id").asString()).isEqualTo(lastRegisteredProviderId.get());
          Integer count =
              jdbcTemplate.queryForObject(
                  "SELECT COUNT(*) FROM t_payment_provider WHERE c_code = ? AND c_deleted = false",
                  Integer.class,
                  code);
          assertThat(count).isEqualTo(expectedCount);
        });

    And(
        "An audit log entry exists for entity type {string} and action {string}",
        (String entityType, String action) -> {
          Integer count =
              jdbcTemplate.queryForObject(
                  "SELECT COUNT(*) FROM t_payment_audit_log WHERE c_entity_type = ? AND c_action ="
                      + " ?",
                  Integer.class,
                  entityType,
                  action);
          assertThat(count).isGreaterThanOrEqualTo(1);
        });
  }
}
