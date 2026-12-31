package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import cm.josias.payment.e2e.KafkaEventVerifier;
import io.cucumber.java8.En;
import java.time.Duration;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class RefundSteps implements En {

  private UUID lastRefundId;

  public RefundSteps(
      HttpClient httpClient, ObjectMapper objectMapper, KafkaEventVerifier kafkaEventVerifier) {
    Before(() -> lastRefundId = null);

    When(
        "I initiate an electronic refund for the remembered transaction with idempotency key"
            + " {string}, amount {int}, currency {string} and reason {string}",
        (String idempotencyKey, Integer amount, String currency, String reason) -> {
          UUID txId = httpClient.lastUpdatedId;
          assertThat(txId).isNotNull();
          String body =
              String.format(
                  "{\"transactionId\":\"%s\",\"amount\":%d,\"currency\":\"%s\","
                      + "\"reason\":\"%s\",\"requestedBy\":\"ADMIN-RFD\"}",
                  txId, amount, currency, reason);
          var res = httpClient.postWithIdempotencyKey("/refunds/electronic", idempotencyKey, body);
          if (res.statusCode() == 201) {
            lastRefundId = UUID.fromString(objectMapper.readTree(res.body()).get("id").asString());
          }
        });

    When(
        "I record a manual refund for the remembered manual payment with idempotency key {string},"
            + " amount {int}, currency {string}, method {string}, confirmed {string} and evidence"
            + " {string}",
        (String idempotencyKey,
            Integer amount,
            String currency,
            String method,
            String confirmed,
            String evidenceRef) -> {
          UUID mpId = httpClient.lastUpdatedId;
          assertThat(mpId).isNotNull();
          String evidenceJson =
              evidenceRef == null || evidenceRef.isBlank()
                  ? ""
                  : String.format(
                      ",\"evidence\":{\"fileReference\":\"%s\",\"fileType\":\"application/pdf\","
                          + "\"uploadedBy\":\"ADMIN-RFD\"}",
                      evidenceRef);
          String body =
              String.format(
                  "{\"originalPaymentType\":\"MANUAL_PAYMENT\",\"originalPaymentId\":\"%s\","
                      + "\"amount\":%d,\"currency\":\"%s\",\"refundMethod\":\"%s\","
                      + "\"reason\":\"manual refund\",\"requestedBy\":\"ADMIN-RFD\","
                      + "\"confirmed\":%s%s}",
                  mpId, amount, currency, method, Boolean.parseBoolean(confirmed), evidenceJson);
          var res = httpClient.postWithIdempotencyKey("/refunds/manual", idempotencyKey, body);
          if (res.statusCode() == 201) {
            lastRefundId = UUID.fromString(objectMapper.readTree(res.body()).get("id").asString());
          }
        });

    When(
        "I confirm the remembered refund with idempotency key {string}",
        (String idempotencyKey) -> {
          assertThat(lastRefundId).isNotNull();
          httpClient.postWithIdempotencyKey(
              "/refunds/" + lastRefundId + "/confirm",
              idempotencyKey,
              "{\"reason\":\"provider settled\"}");
        });

    When(
        "I fail the remembered refund with idempotency key {string} and reason {string}",
        (String idempotencyKey, String reason) -> {
          assertThat(lastRefundId).isNotNull();
          String body =
              String.format("{\"failureCode\":\"DECLINED\",\"failureReason\":\"%s\"}", reason);
          httpClient.postWithIdempotencyKey(
              "/refunds/" + lastRefundId + "/fail", idempotencyKey, body);
        });

    When(
        "I fetch the remembered refund as another application",
        () -> httpClient.get("/refunds/" + lastRefundId));

    When(
        "I fetch the remembered refund evidences",
        () -> httpClient.get("/refunds/" + lastRefundId + "/evidences"));

    And(
        "The refund response has status {string}",
        (String expectedStatus) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
        });

    And(
        "After max {int} seconds, a {string} event is emitted on {string} for the remembered"
            + " refund",
        (Integer timeoutSeconds, String eventType, String channel) -> {
          var captured =
              kafkaEventVerifier.awaitEvent(
                  channel, eventType, lastRefundId, Duration.ofSeconds(timeoutSeconds));
          assertThat(captured.key()).isEqualTo(lastRefundId.toString());
          assertThat(captured.json().get("payload").get("refundId").asString())
              .isEqualTo(lastRefundId.toString());
        });
  }
}
