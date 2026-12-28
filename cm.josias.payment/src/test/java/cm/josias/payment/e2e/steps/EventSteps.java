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
        "After max {int} seconds, I should see that an event with the following data has been"
            + " emitted through the channel {string}",
        (Integer timeoutSeconds, String channel, DataTable table) -> {
          Map<String, String> expected = table.asMaps().getFirst();
          String eventType = expected.get("eventType");
          UUID aggregateId =
              hasValue(expected.get("id"))
                  ? UUID.fromString(expected.get("id"))
                  : httpClient.lastUpdatedId;

          KafkaEventVerifier.CapturedEvent captured =
              kafkaEventVerifier.awaitEvent(
                  channel, eventType, aggregateId, Duration.ofSeconds(timeoutSeconds));

          assertThat(captured.key()).isEqualTo(aggregateId.toString());
          JsonNode envelope = captured.json();
          assertThat(envelope.get("eventId").asString()).isNotBlank();
          assertThat(envelope.get("eventType").asString()).isEqualTo(eventType);
          assertThat(envelope.get("aggregateId").asString()).isEqualTo(aggregateId.toString());
          assertThat(envelope.get("occurredAt").asString()).isNotBlank();

          JsonNode payload = envelope.get("payload");
          assertThat(payload.get("demoId").asString()).isEqualTo(aggregateId.toString());
          if (!"DEMO_DELETED".equals(eventType)) {
            assertThat(payload.get("name").asString()).isEqualTo(expected.get("name"));
            String expectedRef = expected.get("reference");
            if ("DEMO-*".equals(expectedRef)) {
              assertThat(payload.get("reference").asString()).startsWith("DEMO-");
            } else if (hasValue(expectedRef)) {
              assertThat(payload.get("reference").asString()).isEqualTo(expectedRef);
            }
            String expectedDesc = blankToNull(expected.get("description"));
            JsonNode actualDescNode = payload.get("description");
            String actualDesc =
                actualDescNode == null || actualDescNode.isNull()
                    ? null
                    : actualDescNode.asString();
            assertThat(actualDesc).isEqualTo(expectedDesc);
          }
        });

    And(
        "After max {int} seconds, the outbox table should have no pending rows for the last demo",
        (Integer timeoutSeconds) -> {
          UUID aggregateId = httpClient.lastUpdatedId;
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
                            .param("id", aggregateId)
                            .query(Integer.class)
                            .single();
                    assertThat(count).isZero();
                  });
        });

    And(
        "No {string} event should be emitted for demo name {string}",
        (String eventType, String name) ->
            kafkaEventVerifier.assertNoEventWithTypeAndName(
                eventType, name, Duration.ofMillis(800)));

    And(
        "No outbound event should be emitted for demo id {string}",
        (String demoId) ->
            kafkaEventVerifier.assertNoEventForAggregate(
                UUID.fromString(demoId), Duration.ofMillis(800)));

    When(
        "An inbound event with the following data is received",
        (DataTable dataTable) -> {
          for (Map<String, String> row : dataTable.asMaps()) {
            String channel = row.get("channel");
            String eventId = row.get("eventId");
            String eventType = row.get("eventType");
            String demoId = row.get("demoId");

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("demoId", demoId);
            if (hasValue(row.get("name"))) {
              payload.put("name", row.get("name"));
            }
            if (hasValue(row.get("description"))) {
              payload.put("description", row.get("description"));
            }

            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("eventId", eventId);
            envelope.put("eventType", eventType);
            envelope.put("aggregateId", demoId);
            envelope.put("occurredAt", Instant.now().toString());
            envelope.put("payload", payload);

            kafkaTemplate
                .send(channel, demoId, objectMapper.writeValueAsString(envelope))
                .get(10, TimeUnit.SECONDS);
          }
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
        "An inbound event with invalid demoId {string} is received on channel {string} with eventId"
            + " {string}",
        (String badDemoId, String channel, String eventId) -> {
          Map<String, Object> payload = Map.of("demoId", badDemoId, "name", "bad");
          Map<String, Object> envelope = new LinkedHashMap<>();
          envelope.put("eventId", eventId);
          envelope.put("eventType", "DEMO_SYNC_REQUESTED");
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
          Thread.sleep(800);
          Integer count =
              jdbcClient
                  .sql("SELECT count(*) FROM t_inbox_event WHERE c_id = :id")
                  .param("id", eventId)
                  .query(Integer.class)
                  .single();
          assertThat(count).isEqualTo(expectedCount);
        });

    And(
        "The demo identified by {string} in database should still have version {long}",
        (String demoId, Long expectedVersion) -> {
          Long version =
              jdbcClient
                  .sql("SELECT c_version FROM t_demo WHERE c_id = :id AND c_deleted = false")
                  .param("id", UUID.fromString(demoId))
                  .query(Long.class)
                  .single();
          assertThat(version).isEqualTo(expectedVersion);
        });
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  private static boolean hasValue(String value) {
    return value != null && !value.isBlank();
  }
}
