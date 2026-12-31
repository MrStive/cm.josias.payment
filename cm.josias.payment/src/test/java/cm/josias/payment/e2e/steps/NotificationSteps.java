package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import cm.josias.payment.e2e.TestGatewayProvider;
import io.cucumber.java8.En;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class NotificationSteps implements En {

  private UUID lastNotificationId;

  public NotificationSteps(
      HttpClient httpClient, ObjectMapper objectMapper, JdbcTemplate jdbcTemplate) {
    Before(() -> lastNotificationId = null);

    When(
        "I send an authenticated TEST_GATEWAY webhook for the remembered transaction with eventId"
            + " {string}, status {string} and amount {int} {string}",
        (String eventId, String status, Integer amount, String currency) -> {
          UUID txId = httpClient.lastUpdatedId;
          assertThat(txId).isNotNull();
          Map<String, Object> row =
              jdbcTemplate.queryForMap(
                  "SELECT c_internal_reference, c_provider_transaction_id, c_provider_reference"
                      + " FROM t_payment_transaction WHERE c_id = ?",
                  txId);
          String body =
              String.format(
                  "{\"event\":\"charge.completed\",\"data\":{\"eventId\":\"%s\",\"id\":\"%s\","
                      + "\"tx_ref\":\"%s\",\"flw_ref\":\"%s\",\"status\":\"%s\","
                      + "\"amount\":%d,\"currency\":\"%s\"}}",
                  eventId,
                  row.get("c_provider_transaction_id"),
                  row.get("c_internal_reference"),
                  row.get("c_provider_reference"),
                  status,
                  amount,
                  currency);
          var res =
              httpClient.postWebhook(
                  "/webhooks/TEST_GATEWAY",
                  Map.of("x-test-webhook-secret", TestGatewayProvider.WEBHOOK_SECRET),
                  body);
          if (res.statusCode() == 200) {
            lastNotificationId =
                UUID.fromString(objectMapper.readTree(res.body()).get("notificationId").asString());
          }
        });

    When(
        "I send an authenticated TEST_GATEWAY webhook with eventId {string}, providerTxId"
            + " {string}, txRef {string}, status {string} and amount {int} {string}",
        (String eventId,
            String providerTxId,
            String txRef,
            String status,
            Integer amount,
            String currency) -> {
          String body =
              String.format(
                  "{\"event\":\"charge.completed\",\"data\":{\"eventId\":\"%s\",\"id\":\"%s\","
                      + "\"tx_ref\":\"%s\",\"flw_ref\":\"FLW-REF\",\"status\":\"%s\","
                      + "\"amount\":%d,\"currency\":\"%s\"}}",
                  eventId, providerTxId, txRef, status, amount, currency);
          var res =
              httpClient.postWebhook(
                  "/webhooks/TEST_GATEWAY",
                  Map.of("x-test-webhook-secret", TestGatewayProvider.WEBHOOK_SECRET),
                  body);
          if (res.statusCode() == 200) {
            lastNotificationId =
                UUID.fromString(objectMapper.readTree(res.body()).get("notificationId").asString());
          }
        });

    When(
        "I send an unauthenticated webhook to {string} with header {string} value {string} and"
            + " body {string}",
        (String path, String headerName, String headerValue, String body) -> {
          Map<String, String> headers =
              headerName == null || headerName.isBlank()
                  ? Map.of()
                  : Map.of(headerName, headerValue);
          httpClient.postWebhook(path, headers, body);
        });

    When(
        "I replay the remembered notification as admin",
        () -> {
          assertThat(lastNotificationId).isNotNull();
          httpClient.post("/admin/notifications/" + lastNotificationId + "/replay", "{}");
        });

    When(
        "I fetch the remembered notification as admin",
        () -> {
          assertThat(lastNotificationId).isNotNull();
          httpClient.get("/admin/notifications/" + lastNotificationId);
        });

    And(
        "The webhook ack has status {string}",
        (String expectedStatus) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
        });

    And(
        "The notification response has status {string}",
        (String expectedStatus) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("status").asString()).isEqualTo(expectedStatus);
        });

    And(
        "The remembered transaction has status {string} in database",
        (String expectedStatus) -> {
          String status =
              jdbcTemplate.queryForObject(
                  "SELECT c_status FROM t_payment_transaction WHERE c_id = ?",
                  String.class,
                  httpClient.lastUpdatedId);
          assertThat(status).isEqualTo(expectedStatus);
        });

    And(
        "The remembered transaction status history records the remembered notification reference",
        () -> {
          Integer count =
              jdbcTemplate.queryForObject(
                  "SELECT COUNT(1) FROM t_payment_status_history"
                      + " WHERE c_entity_type = 'PAYMENT_TRANSACTION'"
                      + " AND c_entity_id = ?"
                      + " AND c_notification_reference = ?",
                  Integer.class,
                  httpClient.lastUpdatedId.toString(),
                  lastNotificationId.toString());
          assertThat(count).isNotNull().isGreaterThanOrEqualTo(1);
        });

    And(
        "The notifications list contains the remembered notification",
        () -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          var ids = new java.util.ArrayList<String>();
          array.forEach(item -> ids.add(item.get("id").asString()));
          assertThat(ids).contains(lastNotificationId.toString());
        });

    And(
        "No secret header value {string} is stored in t_payment_notification",
        (String secretValue) -> {
          Integer count =
              jdbcTemplate.queryForObject(
                  "SELECT COUNT(1) FROM t_payment_notification WHERE c_raw_payload LIKE ?",
                  Integer.class,
                  "%" + secretValue + "%");
          assertThat(count).isEqualTo(0);
        });
  }
}
