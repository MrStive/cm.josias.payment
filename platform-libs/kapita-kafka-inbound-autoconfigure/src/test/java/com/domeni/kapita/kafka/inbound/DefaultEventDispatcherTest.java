package com.domeni.kapita.kafka.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class DefaultEventDispatcherTest {

  @Mock private InboundEventHandler<TestPayload> testPayloadInboundEventHandler;
  @Mock private InboundEventInbox inboundEventInbox;

  private DefaultEventDispatcher objectUnderTest;

  @BeforeEach
  void setUp() {
    lenient().when(testPayloadInboundEventHandler.eventType()).thenReturn("USER_CREATED");
    lenient().when(testPayloadInboundEventHandler.payloadType()).thenReturn(TestPayload.class);
    ObjectMapper objectMapper = JsonMapper.builder().build();
    objectUnderTest =
        new DefaultEventDispatcher(
            objectMapper,
            new DefaultInboundEventEnvelopeReader(objectMapper),
            List.of(testPayloadInboundEventHandler),
            inboundEventInbox,
            new InboundEventProcessor(inboundEventInbox));
    clearInvocations(testPayloadInboundEventHandler);
  }

  @Test
  void dispatchShouldRouteEventToMatchingHandler() {
    byte[] raw = validRaw("USER_CREATED", "event-1");
    InboundEventContext context = new InboundEventContext("user-created", 0, 10L);
    given(inboundEventInbox.markProcessingIfNew(eq("event-1"), eq("USER_CREATED"), anyString()))
        .willReturn(true);

    objectUnderTest.dispatch(raw, context);

    ArgumentCaptor<TestPayload> payloadCaptor = ArgumentCaptor.forClass(TestPayload.class);
    ArgumentCaptor<InboundEventContext> contextCaptor =
        ArgumentCaptor.forClass(InboundEventContext.class);
    verify(testPayloadInboundEventHandler).handle(payloadCaptor.capture(), contextCaptor.capture());
    verify(inboundEventInbox).markProcessed("event-1");
    assertThat(payloadCaptor.getValue().id()).isEqualTo("user-1");
    assertThat(payloadCaptor.getValue().name()).isEqualTo("john.doe");
    assertThat(contextCaptor.getValue().topic()).isEqualTo("user-created");
    assertThat(contextCaptor.getValue().partition()).isZero();
    assertThat(contextCaptor.getValue().offset()).isEqualTo(10L);
    assertThat(contextCaptor.getValue().eventId()).isEqualTo("event-1");
    assertThat(contextCaptor.getValue().aggregateVersion()).isNull();
    assertThat(contextCaptor.getValue().eventVersion()).isNull();
  }

  @Test
  void dispatchShouldPropagateEnvelopeVersionMetadataToHandlerContext() {
    byte[] raw =
        """
        {
          "eventId": "event-42",
          "eventType": "USER_CREATED",
          "eventVersion": 1,
          "aggregateVersion": 7,
          "payload": {
            "id": "user-42",
            "name": "jane.doe"
          }
        }
        """
            .getBytes(StandardCharsets.UTF_8);
    given(inboundEventInbox.markProcessingIfNew(eq("event-42"), eq("USER_CREATED"), anyString()))
        .willReturn(true);

    objectUnderTest.dispatch(raw, new InboundEventContext("rental.domain.events", 2, 99L));

    ArgumentCaptor<InboundEventContext> contextCaptor =
        ArgumentCaptor.forClass(InboundEventContext.class);
    verify(testPayloadInboundEventHandler).handle(any(TestPayload.class), contextCaptor.capture());
    assertThat(contextCaptor.getValue())
        .isEqualTo(new InboundEventContext("rental.domain.events", 2, 99L, "event-42", 7L, 1));
  }

  @Test
  void dispatchShouldSkipDuplicateEvent() {
    byte[] raw = validRaw("USER_CREATED", "event-1");
    given(inboundEventInbox.markProcessingIfNew(eq("event-1"), eq("USER_CREATED"), anyString()))
        .willReturn(false);

    objectUnderTest.dispatch(raw, new InboundEventContext("user-created", 0, 10L));

    verify(inboundEventInbox).markProcessingIfNew(eq("event-1"), eq("USER_CREATED"), anyString());
    verify(testPayloadInboundEventHandler, never())
        .handle(any(TestPayload.class), any(InboundEventContext.class));
    verify(inboundEventInbox, never()).markProcessed(anyString());
    verifyNoMoreInteractions(inboundEventInbox);
  }

  @Test
  void dispatchShouldQuarantineUnsupportedEventType() {
    byte[] raw = validRaw("USER_UPDATED", "event-1");

    objectUnderTest.dispatch(raw, new InboundEventContext("user-created", 0, 10L));

    verify(inboundEventInbox)
        .quarantine(
            eq("event-1"),
            eq("USER_UPDATED"),
            anyString(),
            contains("unsupported inbound event type"));
    verify(inboundEventInbox, never()).markProcessingIfNew(anyString(), anyString(), anyString());
    verifyNoMoreInteractions(testPayloadInboundEventHandler);
  }

  @Test
  void dispatchShouldQuarantineMissingPayload() {
    byte[] raw =
        """
        {
          "eventId": "event-1",
          "eventType": "USER_CREATED",
          "payload": null
        }
        """
            .getBytes(StandardCharsets.UTF_8);

    objectUnderTest.dispatch(raw, new InboundEventContext("user-created", 0, 10L));

    verify(inboundEventInbox)
        .quarantine(eq("event-1"), eq("USER_CREATED"), anyString(), contains("payload is required"));
    verifyNoInteractions(testPayloadInboundEventHandler);
    verify(inboundEventInbox, never()).markProcessingIfNew(anyString(), anyString(), anyString());
  }

  @Test
  void dispatchShouldQuarantineMalformedJsonWithSyntheticEventId() {
    byte[] raw = "{not-json".getBytes(StandardCharsets.UTF_8);

    objectUnderTest.dispatch(raw, new InboundEventContext("user-created", 0, 10L));

    verify(inboundEventInbox)
        .quarantine(
            contains("invalid-"),
            eq("UNKNOWN"),
            anyString(),
            contains("invalid inbound event payload"));
    verifyNoInteractions(testPayloadInboundEventHandler);
    verify(inboundEventInbox, never()).markProcessingIfNew(anyString(), anyString(), anyString());
  }

  @Test
  void dispatchShouldQuarantinePayloadWithInvalidShape() {
    byte[] raw =
        """
        {
          "eventId": "event-1",
          "eventType": "USER_CREATED",
          "payload": {
            "id": {"nested": true},
            "name": "john.doe"
          }
        }
        """
            .getBytes(StandardCharsets.UTF_8);

    objectUnderTest.dispatch(raw, new InboundEventContext("user-created", 0, 10L));

    verify(inboundEventInbox)
        .quarantine(
            eq("event-1"),
            eq("USER_CREATED"),
            anyString(),
            contains("invalid payload for inbound event type"));
    verify(testPayloadInboundEventHandler, never())
        .handle(any(TestPayload.class), any(InboundEventContext.class));
    verify(inboundEventInbox, never()).markProcessingIfNew(anyString(), anyString(), anyString());
  }

  @Test
  void dispatchShouldRethrowHandlerFailureWhenRetryable() {
    byte[] raw = validRaw("USER_CREATED", "event-1");
    given(inboundEventInbox.markProcessingIfNew(eq("event-1"), eq("USER_CREATED"), anyString()))
        .willReturn(true);
    doThrow(new RuntimeException("boom"))
        .when(testPayloadInboundEventHandler)
        .handle(any(TestPayload.class), any(InboundEventContext.class));
    given(
            inboundEventInbox.recordFailure(
                eq("event-1"), eq("USER_CREATED"), anyString(), contains("boom")))
        .willReturn(InboxFailureOutcome.RETRYABLE);

    assertThatThrownBy(
            () -> objectUnderTest.dispatch(raw, new InboundEventContext("user-created", 0, 10L)))
        .isInstanceOf(RuntimeException.class)
        .hasMessageContaining("boom");

    verify(inboundEventInbox, never()).markProcessed(anyString());
    verify(inboundEventInbox)
        .recordFailure(eq("event-1"), eq("USER_CREATED"), anyString(), contains("boom"));
  }

  @Test
  void dispatchShouldAcknowledgeWhenHandlerFailureIsQuarantined() {
    byte[] raw = validRaw("USER_CREATED", "event-1");
    given(inboundEventInbox.markProcessingIfNew(eq("event-1"), eq("USER_CREATED"), anyString()))
        .willReturn(true);
    doThrow(new RuntimeException("boom"))
        .when(testPayloadInboundEventHandler)
        .handle(any(TestPayload.class), any(InboundEventContext.class));
    given(
            inboundEventInbox.recordFailure(
                eq("event-1"), eq("USER_CREATED"), anyString(), contains("boom")))
        .willReturn(InboxFailureOutcome.QUARANTINED);

    objectUnderTest.dispatch(raw, new InboundEventContext("user-created", 0, 10L));

    verify(inboundEventInbox, never()).markProcessed(anyString());
    verify(inboundEventInbox)
        .recordFailure(eq("event-1"), eq("USER_CREATED"), anyString(), contains("boom"));
  }

  private static byte[] validRaw(String eventType, String eventId) {
    return """
        {
          "eventId": "%s",
          "eventType": "%s",
          "payload": {
            "id": "user-1",
            "name": "john.doe"
          }
        }
        """
        .formatted(eventId, eventType)
        .getBytes(StandardCharsets.UTF_8);
  }

  private record TestPayload(String id, String name) {}
}
