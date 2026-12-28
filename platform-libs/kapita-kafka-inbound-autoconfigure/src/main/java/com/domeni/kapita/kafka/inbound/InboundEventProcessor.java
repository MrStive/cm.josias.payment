package com.domeni.kapita.kafka.inbound;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
public class InboundEventProcessor {

  private final InboundEventInbox inboundEventInbox;

  @Transactional
  public boolean process(
      String eventId, String eventType, String payloadHash, Runnable handlerInvocation) {
    if (!inboundEventInbox.markProcessingIfNew(eventId, eventType, payloadHash)) {
      return false;
    }
    handlerInvocation.run();
    inboundEventInbox.markProcessed(eventId);
    return true;
  }
}
