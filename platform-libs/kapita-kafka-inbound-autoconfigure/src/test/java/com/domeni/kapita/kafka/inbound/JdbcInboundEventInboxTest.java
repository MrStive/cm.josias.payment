package com.domeni.kapita.kafka.inbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.domeni.kapita.kafka.inbound.InboxFailureOutcome;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class JdbcInboundEventInboxTest {

  private static final String HASH = "a".repeat(64);

  @Mock private JdbcTemplate jdbcTemplate;

  private JdbcInboundEventInbox objectUnderTest;

  @BeforeEach
  void setUp() {
    objectUnderTest = new JdbcInboundEventInbox(jdbcTemplate, 3);
  }

  @Test
  void constructorRejectsNonPositiveMaxAttempts() {
    assertThatThrownBy(() -> new JdbcInboundEventInbox(jdbcTemplate, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void markProcessingIfNewReturnsTrueWhenInsertSucceeds() {
    given(jdbcTemplate.update(anyString(), anyString(), anyString(), anyString())).willReturn(1);

    assertThat(objectUnderTest.markProcessingIfNew("event-1", "USER_CREATED", HASH)).isTrue();

    then(jdbcTemplate)
        .should()
        .update(contains("INSERT INTO t_inbox_event"), eq("event-1"), eq("USER_CREATED"), eq(HASH));
  }

  @Test
  void markProcessingIfNewClaimsFailedEvent() {
    given(jdbcTemplate.update(anyString(), anyString(), anyString(), anyString())).willReturn(0);
    given(jdbcTemplate.update(contains("UPDATE t_inbox_event"), eq("event-1"))).willReturn(1);

    assertThat(objectUnderTest.markProcessingIfNew("event-1", "USER_CREATED", HASH)).isTrue();

    then(jdbcTemplate)
        .should()
        .update(contains("WHERE c_id = ? AND c_status = 'FAILED'"), eq("event-1"));
  }

  @Test
  void markProcessingIfNewReturnsFalseForProcessedOrQuarantinedEvent() {
    given(jdbcTemplate.update(anyString(), anyString(), anyString(), anyString())).willReturn(0);
    given(jdbcTemplate.update(contains("UPDATE t_inbox_event"), eq("event-1"))).willReturn(0);

    assertThat(objectUnderTest.markProcessingIfNew("event-1", "USER_CREATED", HASH)).isFalse();
  }

  @Test
  void markProcessedUpdatesOnlyProcessingEvent() {
    objectUnderTest.markProcessed("event-1");

    then(jdbcTemplate)
        .should()
        .update(contains("SET c_status = 'PROCESSED'"), eq("event-1"));
  }

  @Test
  void recordFailureReturnsRetryableWhenBelowMaxAttempts() {
    givenFailureQueryReturns("FAILED");

    InboxFailureOutcome outcome =
        objectUnderTest.recordFailure("event-1", "USER_CREATED", HASH, "boom");

    assertThat(outcome).isEqualTo(InboxFailureOutcome.RETRYABLE);
  }

  @Test
  void recordFailureReturnsQuarantinedWhenMaxAttemptsReached() {
    givenFailureQueryReturns("QUARANTINED");

    InboxFailureOutcome outcome =
        objectUnderTest.recordFailure("event-1", "USER_CREATED", HASH, "boom");

    assertThat(outcome).isEqualTo(InboxFailureOutcome.QUARANTINED);
  }

  @Test
  void recordFailureTruncatesLongError() {
    givenFailureQueryReturns("FAILED");
    String longError = "x".repeat(2500);

    objectUnderTest.recordFailure("event-1", "USER_CREATED", HASH, longError);

    then(jdbcTemplate)
        .should()
        .query(
            contains("ON CONFLICT (c_id) DO UPDATE"),
            any(RowMapper.class),
            eq("event-1"),
            eq("USER_CREATED"),
            eq(3),
            eq(HASH),
            eq("x".repeat(2000)),
            eq(3));
  }

  @Test
  void quarantineInsertsQuarantinedRow() {
    objectUnderTest.quarantine("invalid-hash", "UNKNOWN", HASH, "bad payload");

    then(jdbcTemplate)
        .should()
        .update(
            contains("VALUES (?, ?, 'QUARANTINED'"),
            eq("invalid-hash"),
            eq("UNKNOWN"),
            eq(HASH),
            eq("bad payload"));
  }

  @SuppressWarnings("unchecked")
  private void givenFailureQueryReturns(String status) {
    given(
            jdbcTemplate.query(
                anyString(),
                any(RowMapper.class),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()))
        .willReturn(List.of(status));
  }
}
