package cm.josias.payment.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class KafkaEventVerifier {

  private final ObjectMapper objectMapper;
  private final List<CapturedEvent> events = new CopyOnWriteArrayList<>();

  public KafkaEventVerifier(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @KafkaListener(
      topics = "${payment.messaging.domain-events-topic:payment.domain.events}",
      groupId = "e2e",
      properties = {
        "auto.offset.reset=earliest",
        "key.deserializer=org.apache.kafka.common.serialization.StringDeserializer",
        "value.deserializer=org.apache.kafka.common.serialization.ByteArrayDeserializer"
      })
  public void onEvent(ConsumerRecord<String, byte[]> record) {
    String raw = new String(record.value(), StandardCharsets.UTF_8);
    events.add(new CapturedEvent(record.topic(), record.key(), raw, objectMapper.readTree(raw)));
  }

  public void clear() {
    events.clear();
  }

  public CapturedEvent awaitEvent(
      String channel, String eventType, UUID aggregateId, Duration timeout) {
    await()
        .atMost(timeout)
        .pollInterval(Duration.ofMillis(200))
        .untilAsserted(
            () ->
                assertThat(events)
                    .anyMatch(
                        event ->
                            channel.equals(event.topic())
                                && eventType.equals(text(event.json(), "eventType"))
                                && aggregateId
                                    .toString()
                                    .equals(text(event.json(), "aggregateId"))));
    return events.stream()
        .filter(
            event ->
                channel.equals(event.topic())
                    && eventType.equals(text(event.json(), "eventType"))
                    && aggregateId.toString().equals(text(event.json(), "aggregateId")))
        .findFirst()
        .orElseThrow();
  }

  public void assertNoEventForAggregate(UUID aggregateId, Duration wait)
      throws InterruptedException {
    Thread.sleep(wait.toMillis());
    assertThat(events)
        .noneMatch(event -> aggregateId.toString().equals(text(event.json(), "aggregateId")));
  }

  public void assertNoEventWithTypeAndName(String eventType, String name, Duration wait)
      throws InterruptedException {
    Thread.sleep(wait.toMillis());
    assertThat(events)
        .noneMatch(
            event -> {
              if (!eventType.equals(text(event.json(), "eventType"))) {
                return false;
              }
              JsonNode payload = event.json().get("payload");
              return payload != null && name.equals(text(payload, "name"));
            });
  }

  private static String text(JsonNode node, String field) {
    JsonNode child = node.get(field);
    return child == null || child.isNull() ? null : child.asString();
  }

  public record CapturedEvent(String topic, String key, String raw, JsonNode json) {}
}
