package com.domeni.kapita.kafka.inbound;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
public class DefaultEventDispatcher implements EventDispatcher {

  private static final String UNKNOWN_EVENT_TYPE = "UNKNOWN";
  private static final String INVALID_EVENT_ID_PREFIX = "invalid-";

  private final ObjectMapper objectMapper;
  private final InboundEventEnvelopeReader envelopeReader;
  private final Map<String, InboundEventHandler<?>> handlersByType;
  private final InboundEventInbox inboundEventInbox;
  private final InboundEventProcessor inboundEventProcessor;

  public DefaultEventDispatcher(
      ObjectMapper objectMapper,
      InboundEventEnvelopeReader envelopeReader,
      List<InboundEventHandler<?>> handlers,
      InboundEventInbox inboundEventInbox,
      InboundEventProcessor inboundEventProcessor) {
    this.objectMapper = objectMapper;
    this.envelopeReader = envelopeReader;
    this.handlersByType = indexHandlers(handlers);
    this.inboundEventInbox = inboundEventInbox;
    this.inboundEventProcessor = inboundEventProcessor;
  }

  @Override
  public void dispatch(byte[] raw, InboundEventContext context) {
    String payloadHash = sha256(raw);

    InboundEventEnvelope<JsonNode> envelope;
    try {
      envelope = envelopeReader.read(raw);
    } catch (RuntimeException exception) {
      quarantine(
          syntheticEventId(payloadHash),
          UNKNOWN_EVENT_TYPE,
          payloadHash,
          "invalid inbound event payload: " + describe(exception));
      return;
    }

    if (envelope == null) {
      quarantine(
          syntheticEventId(payloadHash),
          UNKNOWN_EVENT_TYPE,
          payloadHash,
          "inbound event envelope is required");
      return;
    }

    String eventId = trimToNull(envelope.getEventId());
    String eventType = trimToNull(envelope.getEventType());
    JsonNode payloadNode = envelope.getPayload();

    if (eventId == null || eventType == null || payloadNode == null || payloadNode.isNull()) {
      String safeEventId = eventId != null ? eventId : syntheticEventId(payloadHash);
      String safeEventType = eventType != null ? eventType : UNKNOWN_EVENT_TYPE;
      String error = missingFieldMessage(eventId, eventType, payloadNode);
      quarantine(safeEventId, safeEventType, payloadHash, error);
      return;
    }

    InboundEventHandler<?> handler = handlersByType.get(eventType);
    if (handler == null) {
      quarantine(
          eventId, eventType, payloadHash, "unsupported inbound event type: " + eventType);
      return;
    }

    Object payload;
    try {
      payload = objectMapper.treeToValue(payloadNode, handler.payloadType());
    } catch (JacksonException | IllegalArgumentException exception) {
      quarantine(
          eventId,
          eventType,
          payloadHash,
          "invalid payload for inbound event type: " + eventType + " (" + describe(exception) + ")");
      return;
    }

    log.debug(
        "Received inbound event type={} eventId={} topic={} partition={} offset={}",
        eventType,
        eventId,
        context.topic(),
        context.partition(),
        context.offset());

    InboundEventContext enrichedContext =
        new InboundEventContext(
            context.topic(),
            context.partition(),
            context.offset(),
            eventId,
            envelope.getAggregateVersion(),
            envelope.getEventVersion());

    try {
      boolean processed =
          inboundEventProcessor.process(
              eventId,
              eventType,
              payloadHash,
              () -> invokeHandler(handler, payload, enrichedContext));
      if (!processed) {
        log.info("Skipping duplicate inbound event type={} eventId={}", eventType, eventId);
      }
    } catch (RuntimeException exception) {
      InboxFailureOutcome outcome =
          inboundEventInbox.recordFailure(eventId, eventType, payloadHash, describe(exception));
      if (outcome == InboxFailureOutcome.QUARANTINED) {
        log.warn(
            "Quarantined inbound event after handler failure type={} eventId={}",
            eventType,
            eventId,
            exception);
        return;
      }
      throw exception;
    }
  }

  private void quarantine(String eventId, String eventType, String payloadHash, String error) {
    log.warn(
        "Quarantining invalid inbound event type={} eventId={} reason={}",
        eventType,
        eventId,
        error);
    inboundEventInbox.quarantine(eventId, eventType, payloadHash, error);
  }

  private static String missingFieldMessage(
      String eventId, String eventType, JsonNode payloadNode) {
    if (eventId == null) {
      return "inbound event id is required";
    }
    if (eventType == null) {
      return "inbound event type is required";
    }
    if (payloadNode == null || payloadNode.isNull()) {
      return "inbound event payload is required";
    }
    return "invalid inbound event envelope";
  }

  private static String trimToNull(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private static Map<String, InboundEventHandler<?>> indexHandlers(
      List<InboundEventHandler<?>> handlers) {
    Map<String, InboundEventHandler<?>> indexedHandlers = new LinkedHashMap<>();
    handlers.forEach(
        handler -> {
          InboundEventHandler<?> previous =
              indexedHandlers.putIfAbsent(handler.eventType(), handler);
          if (previous != null) {
            throw new IllegalStateException(
                "multiple inbound handlers registered for event type: " + handler.eventType());
          }
        });
    return Map.copyOf(indexedHandlers);
  }

  @SuppressWarnings("unchecked")
  private static void invokeHandler(
      InboundEventHandler<?> handler, Object payload, InboundEventContext context) {
    ((InboundEventHandler<Object>) handler).handle(payload, context);
  }

  private static String describe(Throwable throwable) {
    String message = throwable.getMessage();
    if (message == null || message.isBlank()) {
      return throwable.getClass().getSimpleName();
    }
    return throwable.getClass().getSimpleName() + ": " + message;
  }

  private static String syntheticEventId(String payloadHash) {
    return INVALID_EVENT_ID_PREFIX + payloadHash;
  }

  private static String sha256(byte[] value) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 algorithm is unavailable", exception);
    }
  }
}
