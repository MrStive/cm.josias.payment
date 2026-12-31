package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import io.cucumber.java8.En;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class AuditSteps implements En {

  public AuditSteps(HttpClient httpClient, ObjectMapper objectMapper) {
    When("I call DELETE {string}", httpClient::delete);

    When("I call PUT {string} with raw body {string}", httpClient::put);

    And(
        "The audit log list contains {int} entries with ids {string}",
        (Integer expectedCount, String expectedIdsCsv) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          assertThat(array).hasSize(expectedCount);
          List<String> actualIds = new ArrayList<>();
          array.forEach(item -> actualIds.add(item.get("id").asString()));
          List<String> expectedIds =
              expectedIdsCsv == null || expectedIdsCsv.isBlank()
                  ? List.of()
                  : List.of(expectedIdsCsv.split("\\s*,\\s*"));
          assertThat(actualIds).containsExactlyInAnyOrderElementsOf(expectedIds);
        });

    And(
        "The audit log list contains at least entries with ids {string}",
        (String expectedIdsCsv) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          List<String> actualIds = new ArrayList<>();
          array.forEach(item -> actualIds.add(item.get("id").asString()));
          List<String> expectedIds =
              expectedIdsCsv == null || expectedIdsCsv.isBlank()
                  ? List.of()
                  : List.of(expectedIdsCsv.split("\\s*,\\s*"));
          assertThat(actualIds).containsAll(expectedIds);
        });

    And(
        "The audit log list contains only entries for application {string}",
        (String expectedApplicationId) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          assertThat(array).isNotEmpty();
          array.forEach(
              item ->
                  assertThat(item.get("applicationId").asString())
                      .isEqualTo(expectedApplicationId));
        });

    And(
        "The audit log response has id {string} and applicationId {string}",
        (String expectedId, String expectedApplicationId) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("id").asString()).isEqualTo(expectedId);
          assertThat(node.get("applicationId").asString()).isEqualTo(expectedApplicationId);
        });
  }
}
