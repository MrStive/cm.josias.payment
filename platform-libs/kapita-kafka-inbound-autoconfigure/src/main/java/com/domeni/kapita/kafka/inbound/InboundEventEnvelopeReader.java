package com.domeni.kapita.kafka.inbound;

import tools.jackson.databind.JsonNode;

public interface InboundEventEnvelopeReader {

  InboundEventEnvelope<JsonNode> read(byte[] raw);
}
