package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import io.cucumber.datatable.DataTable;
import io.cucumber.java8.En;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.Builder;
import org.awaitility.Awaitility;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class DemoSteps implements En {

  private final HttpClient httpClient;
  private final ObjectMapper objectMapper;
  private DemoRow fetchedDemo;
  private List<DemoRow> fetchedDemos;
  private UUID previousPageItemId;

  public DemoSteps(JdbcClient jdbcClient, HttpClient httpClient, ObjectMapper objectMapper) {
    this.httpClient = httpClient;
    this.objectMapper = objectMapper;

    Given(
        "I assume that the demos with the following data are inside the database",
        (DataTable dataTable) -> {
          List<DemoData> actual =
              jdbcClient
                  .sql("SELECT c_id, c_name, c_reference, c_description, c_deleted FROM t_demo")
                  .query(
                      (rs, _) ->
                          DemoData.builder()
                              .id(UUID.fromString(rs.getString("c_id")))
                              .name(rs.getString("c_name"))
                              .reference(rs.getString("c_reference"))
                              .description(rs.getString("c_description"))
                              .deleted(rs.getBoolean("c_deleted"))
                              .build())
                  .list();

          List<DemoData> expected =
              dataTable.asMaps().stream()
                  .map(
                      row ->
                          DemoData.builder()
                              .id(UUID.fromString(row.get("id")))
                              .name(row.get("name"))
                              .reference(row.get("reference"))
                              .description(blankToNull(row.get("description")))
                              .deleted(Boolean.parseBoolean(row.get("deleted")))
                              .build())
                  .toList();

          assertThat(actual).containsAll(expected);
        });

    Given(
        "I assume that the demos with the following data are not inside the database",
        (DataTable dataTable) -> {
          List<UUID> existingIds =
              jdbcClient.sql("SELECT c_id FROM t_demo").query(UUID.class).list();
          List<UUID> unexpectedIds =
              dataTable.asMaps().stream().map(row -> UUID.fromString(row.get("id"))).toList();
          assertThat(existingIds).doesNotContainAnyElementsOf(unexpectedIds);
        });

    Given(
        "I assume that no demo with the following name is inside the database",
        (DataTable dataTable) -> {
          for (Map<String, String> row : dataTable.asMaps()) {
            Integer count =
                jdbcClient
                    .sql("SELECT COUNT(*) FROM t_demo WHERE c_name = ? AND c_deleted = false")
                    .param(row.get("name"))
                    .query(Integer.class)
                    .single();
            assertThat(count).isZero();
          }
        });

    When(
        "I create the Demo with the following data",
        (DataTable dataTable) -> {
          Map<String, String> row = dataTable.asMaps().getFirst();
          HttpClient.HttpResponse response = httpClient.post("/demos", toCreatePayload(row));
          assertThat(response.statusCode())
              .withFailMessage(
                  "Expected 201 but got %s: %s", response.statusCode(), response.body())
              .isEqualTo(201);
          DemoRow created = parseDemo(response.body());
          this.fetchedDemo = created;
          this.httpClient.lastUpdatedId = created.id();
          this.httpClient.lastDemoReference = created.reference();
        });

    When(
        "I try to create a new Demo with the following data",
        (DataTable dataTable) -> {
          Map<String, String> row = dataTable.asMaps().getFirst();
          httpClient.post("/demos", toCreatePayload(row));
        });

    When(
        "I try to create a new Demo with raw payload {string}",
        (String rawPayload) -> httpClient.post("/demos", rawPayload));

    When(
        "I fetch demo identified by {string}",
        (String demoId) -> {
          HttpClient.HttpResponse response = httpClient.get("/demos/" + demoId);
          assertThat(response.statusCode())
              .withFailMessage(
                  "Expected 200 but got %s: %s", response.statusCode(), response.body())
              .isEqualTo(200);
          this.fetchedDemo = parseDemo(response.body());
        });

    When(
        "I try to fetch demo identified by {string}",
        (String demoId) -> httpClient.get("/demos/" + demoId));

    When(
        "I fetch all demos",
        () -> {
          HttpClient.HttpResponse response = httpClient.get("/demos");
          assertThat(response.statusCode())
              .withFailMessage(
                  "Expected 200 but got %s: %s", response.statusCode(), response.body())
              .isEqualTo(200);
          this.fetchedDemos = parseDemoList(response.body());
        });

    When(
        "I fetch all demos with page {int} and size {int}",
        (Integer page, Integer size) -> {
          if (this.fetchedDemos != null && this.fetchedDemos.size() == 1) {
            this.previousPageItemId = this.fetchedDemos.getFirst().id();
          }
          HttpClient.HttpResponse response =
              httpClient.get("/demos?page=" + page + "&size=" + size);
          assertThat(response.statusCode())
              .withFailMessage(
                  "Expected 200 but got %s: %s", response.statusCode(), response.body())
              .isEqualTo(200);
          this.fetchedDemos = parseDemoList(response.body());
        });

    When(
        "I try to fetch all demos with page {int} and size {int}",
        (Integer page, Integer size) -> httpClient.get("/demos?page=" + page + "&size=" + size));

    When(
        "I update the Demo identified by {string} with the following data",
        (String demoId, DataTable dataTable) -> {
          Map<String, String> row = dataTable.asMaps().getFirst();
          this.httpClient.lastUpdatedId = UUID.fromString(demoId);
          HttpClient.HttpResponse response =
              httpClient.put("/demos/" + demoId, toUpdatePayload(row));
          assertThat(response.statusCode())
              .withFailMessage(
                  "Expected 200 but got %s: %s", response.statusCode(), response.body())
              .isEqualTo(200);
          DemoRow updated = parseDemo(response.body());
          this.fetchedDemo = updated;
          this.httpClient.lastDemoReference = updated.reference();
        });

    When(
        "I try to update the Demo identified by {string} with the following data",
        (String demoId, DataTable dataTable) -> {
          Map<String, String> row = dataTable.asMaps().getFirst();
          this.httpClient.lastUpdatedId = UUID.fromString(demoId);
          httpClient.put("/demos/" + demoId, toUpdatePayload(row));
        });

    When(
        "I try to update the Demo identified by {string} with raw payload {string}",
        (String demoId, String rawPayload) -> {
          this.httpClient.lastUpdatedId = UUID.fromString(demoId);
          httpClient.put("/demos/" + demoId, rawPayload);
        });

    When(
        "I delete the Demo identified by {string}",
        (String demoId) -> {
          this.httpClient.lastUpdatedId = UUID.fromString(demoId);
          HttpClient.HttpResponse response = httpClient.delete("/demos/" + demoId);
          assertThat(response.statusCode())
              .withFailMessage(
                  "Expected 204 but got %s: %s", response.statusCode(), response.body())
              .isEqualTo(204);
        });

    When(
        "I try to delete the Demo identified by {string}",
        (String demoId) -> {
          this.httpClient.lastUpdatedId = UUID.fromString(demoId);
          httpClient.delete("/demos/" + demoId);
        });

    Then(
        "I should see that demo with the following data has been fetched",
        (DataTable dataTable) -> {
          Map<String, String> expected = dataTable.asMaps().getFirst();
          assertThat(this.fetchedDemo.id()).isEqualTo(UUID.fromString(expected.get("id")));
          assertThat(this.fetchedDemo.name()).isEqualTo(expected.get("name"));
          assertThat(this.fetchedDemo.reference()).isEqualTo(expected.get("reference"));
          assertThat(this.fetchedDemo.description())
              .isEqualTo(blankToNull(expected.get("description")));
        });

    Then(
        "I should see that the following demos are among the fetched ones",
        (DataTable dataTable) -> {
          List<DemoRow> expected =
              dataTable.asMaps().stream()
                  .map(
                      row ->
                          new DemoRow(
                              UUID.fromString(row.get("id")),
                              row.get("name"),
                              row.get("reference"),
                              blankToNull(row.get("description"))))
                  .toList();
          assertThat(this.fetchedDemos).containsAll(expected);
        });

    And(
        "I should see that the following demos are not among the fetched ones",
        (DataTable dataTable) -> {
          List<UUID> unexpectedIds =
              dataTable.asMaps().stream().map(row -> UUID.fromString(row.get("id"))).toList();
          assertThat(this.fetchedDemos)
              .extracting(DemoRow::id)
              .doesNotContainAnyElementsOf(unexpectedIds);
        });

    Then(
        "I should see that {int} demo has been fetched",
        (Integer expectedSize) -> assertThat(this.fetchedDemos).hasSize(expectedSize));

    And(
        "I should see that the fetched demo differs from the previous page",
        () -> {
          assertThat(this.previousPageItemId).isNotNull();
          assertThat(this.fetchedDemos.getFirst().id()).isNotEqualTo(this.previousPageItemId);
        });

    Then(
        "After max {int} seconds, I should see that the demo with the following data is persisted"
            + " in the database",
        (Integer maxSeconds, DataTable dataTable) -> {
          Map<String, String> expected = dataTable.asMaps().getFirst();
          UUID expectedId =
              hasValue(expected.get("id"))
                  ? UUID.fromString(expected.get("id"))
                  : httpClient.lastUpdatedId;
          String expectedRef = expected.get("reference");
          String expectedName = expected.get("name");
          String expectedDescription = blankToNull(expected.get("description"));
          boolean expectedDeleted = Boolean.parseBoolean(expected.get("deleted"));

          Awaitility.await()
              .atMost(maxSeconds, TimeUnit.SECONDS)
              .untilAsserted(
                  () -> {
                    DemoData persisted =
                        jdbcClient
                            .sql(
                                """
                                SELECT c_id, c_name, c_reference, c_description, c_deleted
                                FROM t_demo
                                WHERE c_id = :id
                                """)
                            .param("id", expectedId)
                            .query(
                                (rs, _) ->
                                    DemoData.builder()
                                        .id(UUID.fromString(rs.getString("c_id")))
                                        .name(rs.getString("c_name"))
                                        .reference(rs.getString("c_reference"))
                                        .description(rs.getString("c_description"))
                                        .deleted(rs.getBoolean("c_deleted"))
                                        .build())
                            .optional()
                            .orElseThrow();
                    assertThat(persisted.name()).isEqualTo(expectedName);
                    assertThat(persisted.description()).isEqualTo(expectedDescription);
                    assertThat(persisted.deleted()).isEqualTo(expectedDeleted);
                    if ("DEMO-*".equals(expectedRef)) {
                      assertThat(persisted.reference()).startsWith("DEMO-");
                    } else if (hasValue(expectedRef)) {
                      assertThat(persisted.reference()).isEqualTo(expectedRef);
                    }
                  });
        });

    And(
        "I should see that the Demo's immutable fields have not been modified",
        (DataTable dataTable) -> {
          Map<String, String> expected = dataTable.asMaps().getFirst();
          UUID expectedId = UUID.fromString(expected.get("id"));
          String expectedReference = expected.get("reference");

          var row =
              jdbcClient
                  .sql("SELECT c_id, c_reference FROM t_demo WHERE c_id = :id")
                  .param("id", expectedId)
                  .query()
                  .singleRow();
          assertThat(row.get("c_id")).isEqualTo(expectedId);
          assertThat(row.get("c_reference")).isEqualTo(expectedReference);
        });
  }

  private String toCreatePayload(Map<String, String> row) {
    String name = row.get("name");
    String description = row.get("description");
    if (description == null || description.isBlank()) {
      return objectMapper.writeValueAsString(Map.of("name", Objects.requireNonNullElse(name, "")));
    }
    return objectMapper.writeValueAsString(
        Map.of("name", Objects.requireNonNullElse(name, ""), "description", description));
  }

  private String toUpdatePayload(Map<String, String> row) {
    String name = Objects.requireNonNullElse(row.get("name"), "");
    String description = Objects.requireNonNullElse(row.get("description"), "");
    return objectMapper.writeValueAsString(Map.of("name", name, "description", description));
  }

  private DemoRow parseDemo(String body) {
    JsonNode json = objectMapper.readTree(body);
    return toDemoRow(json);
  }

  private List<DemoRow> parseDemoList(String body) {
    JsonNode array = objectMapper.readTree(body);
    assertThat(array.isArray()).isTrue();
    return array.valueStream().map(this::toDemoRow).toList();
  }

  private DemoRow toDemoRow(JsonNode node) {
    JsonNode descNode = node.get("description");
    String description = descNode == null || descNode.isNull() ? null : descNode.asString();
    return new DemoRow(
        UUID.fromString(node.get("id").asString()),
        node.get("name").asString(),
        node.get("reference").asString(),
        description);
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  private static boolean hasValue(String value) {
    return value != null && !value.isBlank();
  }

  @Builder
  record DemoData(UUID id, String name, String reference, String description, boolean deleted) {}

  record DemoRow(UUID id, String name, String reference, String description) {}
}
