package cm.josias.payment.adapter.outbound.messaging;

import cm.josias.generated.payment.adapter.outbound.messaging.DemoCreatedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.DemoDeletedEventDTO;
import cm.josias.generated.payment.adapter.outbound.messaging.DemoUpdatedEventDTO;
import cm.josias.payment.domain.demo.DemoCreatedEvent;
import cm.josias.payment.domain.demo.DemoDeletedEvent;
import cm.josias.payment.domain.demo.DemoUpdatedEvent;
import java.util.HashMap;
import java.util.Map;
import tools.jackson.databind.ObjectMapper;

/** Maps mutable domain events to the stable outbound DTOs generated from the event contract. */
public class DomainEventContractMapper {

  private final ObjectMapper objectMapper;

  public DomainEventContractMapper(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public Object toContractPayload(String type, Object event) {
    Map<String, Object> values = values(type, event);
    Class<?> contractType = contractType(type);
    return objectMapper.convertValue(values, contractType);
  }

  private Map<String, Object> values(String type, Object event) {
    if (event instanceof DemoCreatedEvent e) {
      return map(
          "demoId", e.id().value(),
          "name", e.name().value(),
          "reference", e.reference().value(),
          "description", e.description().value());
    }
    if (event instanceof DemoUpdatedEvent e) {
      return map(
          "demoId", e.id().value(),
          "name", e.name().value(),
          "reference", e.reference().value(),
          "description", e.description().value());
    }
    if (event instanceof DemoDeletedEvent e) {
      return map("demoId", e.id().value());
    }
    throw new IllegalArgumentException("Unsupported domain event type: " + type);
  }

  private Map<String, Object> map(Object... entries) {
    Map<String, Object> result = new HashMap<>();
    for (int i = 0; i < entries.length; i += 2) {
      result.put((String) entries[i], entries[i + 1]);
    }
    return result;
  }

  private Class<?> contractType(String type) {
    return switch (type) {
      case "DEMO_CREATED" -> DemoCreatedEventDTO.class;
      case "DEMO_UPDATED" -> DemoUpdatedEventDTO.class;
      case "DEMO_DELETED" -> DemoDeletedEventDTO.class;
      default -> throw new IllegalArgumentException("Unsupported domain event type: " + type);
    };
  }
}
