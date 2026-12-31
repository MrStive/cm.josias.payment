package cm.josias.payment.e2e.steps;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.e2e.HttpClient;
import io.cucumber.java8.En;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class ReconciliationSteps implements En {

  private UUID lastAnomalyId;

  public ReconciliationSteps(
      HttpClient httpClient, ObjectMapper objectMapper, JdbcTemplate jdbcTemplate) {
    Before(() -> lastAnomalyId = null);

    When(
        "I import a reconciliation statement for the remembered transaction with discrepancy"
            + " entries",
        () -> {
          UUID txId = httpClient.lastUpdatedId;
          assertThat(txId).isNotNull();
          var row =
              jdbcTemplate.queryForMap(
                  "SELECT c_internal_reference, c_provider_transaction_id FROM"
                      + " t_payment_transaction WHERE c_id = ?",
                  txId);
          String internalRef = String.valueOf(row.get("c_internal_reference"));
          String providerTxId = String.valueOf(row.get("c_provider_transaction_id"));
          String today = LocalDate.now(ZoneOffset.UTC).toString();
          String body =
              String.format(
                  "{\"providerCode\":\"TEST_GATEWAY\",\"from\":\"%s\",\"to\":\"%s\","
                      + "\"entries\":["
                      + "{\"providerTransactionId\":\"%s\",\"internalReference\":\"%s\","
                      + "\"amount\":11111,\"currency\":\"XAF\",\"status\":\"successful\"},"
                      + "{\"providerTransactionId\":\"%s\",\"internalReference\":\"%s\","
                      + "\"amount\":11111,\"currency\":\"XAF\",\"status\":\"successful\"},"
                      + "{\"providerTransactionId\":\"TG-GHOST-1\","
                      + "\"internalReference\":\"PAY-GHOST-1\","
                      + "\"amount\":9000,\"currency\":\"XAF\",\"status\":\"successful\"},"
                      + "{\"providerTransactionId\":\"TG-UNK-1\","
                      + "\"internalReference\":\"PAY-UNK-1\","
                      + "\"amount\":5000,\"currency\":\"XAF\",\"status\":\"failed\"}"
                      + "]}",
                  today, today, providerTxId, internalRef, providerTxId, internalRef);
          var res = httpClient.post("/admin/reconciliation/import", body);
          if (res.statusCode() == 200) {
            JsonNode ids = objectMapper.readTree(res.body()).get("anomalyIds");
            if (ids != null && ids.size() > 0) {
              lastAnomalyId = UUID.fromString(ids.get(0).asString());
            }
          }
        });

    When(
        "I run provider API reconciliation for {string}",
        (String providerCode) -> {
          String today = LocalDate.now(ZoneOffset.UTC).toString();
          String body =
              String.format(
                  "{\"providerCode\":\"%s\",\"from\":\"%s\",\"to\":\"%s\",\"currency\":\"XAF\"}",
                  providerCode, today, today);
          httpClient.post("/admin/reconciliation/run", body);
        });

    When(
        "I trigger pending transaction verification with limit {int}",
        (Integer limit) ->
            httpClient.post("/admin/reconciliation/verify-pending?limit=" + limit, "{}"));

    When(
        "I resolve the remembered anomaly with action {string}, actor {string} and notes {string}",
        (String action, String actor, String notes) -> {
          assertThat(lastAnomalyId).isNotNull();
          String body =
              String.format(
                  "{\"action\":\"%s\",\"actor\":\"%s\",\"notes\":\"%s\"}", action, actor, notes);
          httpClient.post("/admin/reconciliation/anomalies/" + lastAnomalyId + "/resolve", body);
        });

    And(
        "The reconciliation summary reports at least {int} anomalies",
        (Integer minAnomalies) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("anomaliesDetected").asInt()).isGreaterThanOrEqualTo(minAnomalies);
        });

    And(
        "The anomalies list contains types {string}",
        (String csvTypes) -> {
          JsonNode array = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(array.isArray()).isTrue();
          var actual = new ArrayList<String>();
          array.forEach(item -> actual.add(item.get("anomalyType").asString()));
          assertThat(actual).contains(csvTypes.split("\\s*,\\s*"));
        });

    And(
        "The anomaly response has resolutionStatus {string}",
        (String expectedStatus) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("resolutionStatus").asString()).isEqualTo(expectedStatus);
        });

    And(
        "The pending verification summary reports checkedCount at least {int}",
        (Integer minChecked) -> {
          JsonNode node = objectMapper.readTree(httpClient.getLastResponse().rawBody());
          assertThat(node.get("checkedCount").asInt()).isGreaterThanOrEqualTo(minChecked);
        });
  }
}
