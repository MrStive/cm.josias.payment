package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import cm.josias.payment.e2e.KafkaEventVerifier;
import io.cucumber.java8.En;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;

public class CommonSteps implements En {

  @LocalServerPort private int port;

  public CommonSteps(HttpClient httpClient, KafkaEventVerifier kafkaEventVerifier) {
    Before(
        () -> {
          httpClient.initPort(port);
          httpClient.reset();
          kafkaEventVerifier.clear();
        });

    Given(
        "I am connected as user id {string} with the scopes {string}", httpClient::authenticateAs);

    Given(
        "I am connected as application {string} and user id {string} with the scopes {string}",
        httpClient::authenticateAsApplication);

    Given(
        "I am connected via azp as application {string} and user id {string} with the scopes"
            + " {string}",
        httpClient::authenticateViaAzp);

    Given("I am not authenticated", httpClient::unauthenticated);

    Given("I am connected with an {string} token", httpClient::authenticateWithSpecialToken);

    Given("I use the request id {string}", httpClient::setRequestId);

    Then(
        "The last request succeeded with the http status {string}",
        (String httpStatus) ->
            assertThat(httpClient.getLastResponse().status())
                .withFailMessage(
                    "Expected %s but got %s with body: %s",
                    httpStatus,
                    httpClient.getLastResponse().status(),
                    httpClient.getLastResponse().rawBody())
                .isEqualTo(HttpStatus.valueOf(httpStatus.toUpperCase())));

    Then(
        "The last request failed with the http status {string} and error code {string}",
        (String httpStatus, String errorCode) -> {
          var last = httpClient.getLastResponse();
          assertThat(last.status())
              .withFailMessage(
                  "Expected %s (%s) but got %s (%s) with body: %s",
                  httpStatus, errorCode, last.status(), last.errorCode(), last.rawBody())
              .isEqualTo(HttpStatus.valueOf(httpStatus.toUpperCase()));
          if (errorCode != null && !errorCode.isBlank()) {
            assertThat(last.errorCode()).isEqualTo(errorCode);
          } else {
            assertThat(last.errorCode()).isBlank();
          }
        });

    And(
        "The last error response has path {string} and traceId {string}",
        (String expectedPath, String expectedTraceId) -> {
          var last = httpClient.getLastResponse();
          assertThat(last.path()).isEqualTo(expectedPath);
          assertThat(last.traceId()).isEqualTo(expectedTraceId);
        });
  }
}
