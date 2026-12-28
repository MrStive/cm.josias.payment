package com.domeni.kapita.kafka.inbound;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@RequiredArgsConstructor
public class DefaultInboundEventEnvelopeReader implements InboundEventEnvelopeReader {

  private final ObjectMapper objectMapper;

  @Override
  public InboundEventEnvelope<JsonNode> read(byte[] raw) {
    try {
      return objectMapper.readValue(raw, new TypeReference<InboundEventEnvelope<JsonNode>>() {});
    } catch (JacksonException exception) {
      throw new IllegalArgumentException("invalid inbound event payload", exception);
    }
  }
}
