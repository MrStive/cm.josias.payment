package com.domeni.kapita.kafka.inbound;

import org.jspecify.annotations.Nullable;

public record InboundEventContext(
    String topic,
    int partition,
    long offset,
    @Nullable String eventId,
    @Nullable Long aggregateVersion,
    @Nullable Integer eventVersion) {

  public InboundEventContext(String topic, int partition, long offset) {
    this(topic, partition, offset, null, null, null);
  }
}
