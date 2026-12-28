package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import io.cucumber.java8.En;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class SecuritySteps implements En {

  public SecuritySteps(HttpClient httpClient, ObjectMapper objectMapper) {
    When("I call GET {string}", httpClient::get);

    And(
        "The health response has status {string} without details",
        (String expectedStatus) -> {
          JsonNode json = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(json.get("status").asString()).isEqualTo(expectedStatus);
          assertThat(json.has("components")).isFalse();
        });
  }
}
