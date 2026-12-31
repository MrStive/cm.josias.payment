package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import cm.josias.payment.e2e.HttpClient;
import cm.josias.payment.e2e.KafkaEventVerifier;
import io.cucumber.datatable.DataTable;
import io.cucumber.java8.En;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class EventSteps implements En {

  public EventSteps(
      KafkaTemplate<String, String> kafkaTemplate,
      KafkaEventVerifier kafkaEventVerifier,
      JdbcClient jdbcClient,
      HttpClient httpClient,
      ObjectMapper objectMapper) {

    Then(
        "After max {int} seconds, a {string} event is emitted on {string} for payment request"
            + " {string}",
        (Integer timeoutSeconds, String eventType, String channel, String requestIdRaw) -> {
          UUID requestId =
              "LAST".equalsIgnoreCase(requestIdRaw)
                  ? httpClient.lastUpdatedId
                  : UUID.fromString(requestIdRaw);
          KafkaEventVerifier.CapturedEvent captured =
              kafkaEventVerifier.awaitEvent(
                  channel, eventType, requestId, Duration.ofSeconds(timeoutSeconds));
          assertThat(captured.key()).isEqualTo(requestId.toString());
          JsonNode envelope = captured.json();
          assertThat(envelope.get("eventId").asString()).isNotBlank();
          assertThat(envelope.get("eventType").asString()).isEqualTo(eventType);
          assertThat(envelope.get("aggregateId").asString()).isEqualTo(requestId.toString());
          assertThat(envelope.get("payload").get("paymentRequestId").asString())
              .isEqualTo(requestId.toString());
        });

    And(
        "After max {int} seconds, the outbox table has no pending rows for payment request"
            + " {string}",
        (Integer timeoutSeconds, String requestIdRaw) -> {
          UUID requestId =
              "LAST".equalsIgnoreCase(requestIdRaw)
                  ? httpClient.lastUpdatedId
                  : UUID.fromString(requestIdRaw);
          await()
              .atMost(Duration.ofSeconds(timeoutSeconds))
              .pollInterval(Duration.ofMillis(200))
              .untilAsserted(
                  () -> {
                    Integer count =
                        jdbcClient
                            .sql(
                                "SELECT count(*) FROM t_domain_event_outbox WHERE c_aggregate_id ="
                                    + " :id")
                            .param("id", requestId)
                            .query(Integer.class)
                            .single();
                    assertThat(count).isZero();
                  });
        });

    When(
        "A PaymentRequestCancelRequested inbound event is sent on {string} with eventId {string},"
            + " applicationId {string}, paymentRequestId {string} and reason {string}",
        (String channel,
            String eventId,
            String applicationId,
            String paymentRequestId,
            String reason) -> {
          Map<String, Object> payload = new LinkedHashMap<>();
          payload.put("applicationId", applicationId);
          payload.put("paymentRequestId", paymentRequestId);
          payload.put("requestedBy", "INBOUND-CALLER");
          payload.put("reason", reason);
          Map<String, Object> envelope = new LinkedHashMap<>();
          envelope.put("eventId", eventId);
          envelope.put("eventType", "PaymentRequestCancelRequested");
          envelope.put("aggregateId", paymentRequestId);
          envelope.put("occurredAt", Instant.now().toString());
          envelope.put("payload", payload);
          kafkaTemplate
              .send(channel, paymentRequestId, objectMapper.writeValueAsString(envelope))
              .get(10, TimeUnit.SECONDS);
        });

    When(
        "An invalid raw inbound payload {string} is received on channel {string}",
        (String rawPayload, String channel) ->
            kafkaTemplate.send(channel, "invalid-key", rawPayload).get(10, TimeUnit.SECONDS));

    When(
        "An inbound event without payload field is received on channel {string} with eventId"
            + " {string} and eventType {string}",
        (String channel, String eventId, String eventType) -> {
          Map<String, Object> envelope = new LinkedHashMap<>();
          envelope.put("eventId", eventId);
          envelope.put("eventType", eventType);
          envelope.put("aggregateId", UUID.randomUUID().toString());
          envelope.put("occurredAt", Instant.now().toString());
          kafkaTemplate
              .send(channel, eventId, objectMapper.writeValueAsString(envelope))
              .get(10, TimeUnit.SECONDS);
        });

    When(
        "An inbound event with invalid paymentRequestId {string} is received on channel {string}"
            + " with eventId {string}",
        (String badId, String channel, String eventId) -> {
          Map<String, Object> payload =
              Map.of(
                  "applicationId",
                  "APP-ALPHA",
                  "paymentRequestId",
                  badId,
                  "reason",
                  "invalid uuid");
          Map<String, Object> envelope = new LinkedHashMap<>();
          envelope.put("eventId", eventId);
          envelope.put("eventType", "PaymentRequestCancelRequested");
          envelope.put("aggregateId", UUID.randomUUID().toString());
          envelope.put("occurredAt", Instant.now().toString());
          envelope.put("payload", payload);
          kafkaTemplate
              .send(channel, eventId, objectMapper.writeValueAsString(envelope))
              .get(10, TimeUnit.SECONDS);
        });

    Then(
        "After max {int} seconds, I should see that the inbox event with the following data is"
            + " persisted in the database",
        (Integer timeoutSeconds, DataTable dataTable) -> {
          Map<String, String> expected = dataTable.asMaps().getFirst();
          String eventId = expected.get("id");
          await()
              .atMost(Duration.ofSeconds(timeoutSeconds))
              .pollInterval(Duration.ofMillis(200))
              .untilAsserted(
                  () -> {
                    var rows =
                        jdbcClient
                            .sql(
                                """
                                SELECT c_type, c_status, c_payload_hash, c_last_error, c_processed_at
                                FROM t_inbox_event
                                WHERE c_id = :id
                                """)
                            .param("id", eventId)
                            .query()
                            .listOfRows();
                    assertThat(rows).hasSize(1);
                    var row = rows.getFirst();
                    assertThat(row.get("c_status")).isEqualTo(expected.get("status"));
                    if (hasValue(expected.get("type"))) {
                      assertThat(row.get("c_type")).isEqualTo(expected.get("type"));
                    }
                    assertThat((String) row.get("c_payload_hash")).hasSize(64);
                    if ("PROCESSED".equals(expected.get("status"))) {
                      assertThat(row.get("c_processed_at")).isNotNull();
                    }
                    if (hasValue(expected.get("errorContains"))) {
                      assertThat((String) row.get("c_last_error"))
                          .contains(expected.get("errorContains"));
                    }
                  });
        });

    Then(
        "After max {int} seconds, I should see that an invalid inbox event with status {string} is"
            + " persisted in the database",
        (Integer timeoutSeconds, String status) ->
            await()
                .atMost(Duration.ofSeconds(timeoutSeconds))
                .pollInterval(Duration.ofMillis(200))
                .untilAsserted(
                    () -> {
                      Integer count =
                          jdbcClient
                              .sql(
                                  """
                                  SELECT count(*) FROM t_inbox_event
                                  WHERE c_id LIKE 'invalid-%' AND c_status = :status
                                  """)
                              .param("status", status)
                              .query(Integer.class)
                              .single();
                      assertThat(count).isGreaterThanOrEqualTo(1);
                    }));

    And(
        "Only {int} inbox entry should exist for event id {string}",
        (Integer expectedCount, String eventId) -> {
          Thread.sleep(600);
          Integer count =
              jdbcClient
                  .sql("SELECT count(*) FROM t_inbox_event WHERE c_id = :id")
                  .param("id", eventId)
                  .query(Integer.class)
                  .single();
          assertThat(count).isEqualTo(expectedCount);
        });
  }

  private static boolean hasValue(String value) {
    return value != null && !value.isBlank();
  }
}
