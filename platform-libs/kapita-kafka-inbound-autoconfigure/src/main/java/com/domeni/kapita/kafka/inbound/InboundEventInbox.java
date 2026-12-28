package com.domeni.kapita.kafka.inbound;

public interface InboundEventInbox {

  boolean markProcessingIfNew(String eventId, String eventType, String payloadHash);

  void markProcessed(String eventId);

  InboxFailureOutcome recordFailure(
      String eventId, String eventType, String payloadHash, String error);

  void quarantine(String eventId, String eventType, String payloadHash, String error);
}
