package cm.josias.payment.adapter.rest.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

  private final CorrelationIdFilter filter = new CorrelationIdFilter();

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void shouldPreserveValidUuidCorrelationIdAndClearMdcAfterRequest() throws Exception {
    UUID expected = UUID.randomUUID();
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/payment-requests");
    request.addHeader(CorrelationIdFilter.HEADER, expected.toString());
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> seenInChain = new AtomicReference<>();

    filter.doFilter(
        request, response, (req, res) -> seenInChain.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

    assertThat(seenInChain.get()).isEqualTo(expected.toString());
    assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(expected.toString());
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void shouldClearMdcEvenWhenFilterChainThrows() {
    UUID expected = UUID.randomUUID();
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/payment-requests");
    request.addHeader(CorrelationIdFilter.HEADER, expected.toString());
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(
            () ->
                filter.doFilter(
                    request,
                    response,
                    (req, res) -> {
                      throw new IllegalStateException("boom");
                    }))
        .isInstanceOf(IllegalStateException.class);

    assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo(expected.toString());
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void shouldGenerateValidUuidWhenHeaderMissingOrInvalid() throws Exception {
    MockHttpServletRequest missingHeaderRequest =
        new MockHttpServletRequest("GET", "/payment-requests");
    MockHttpServletResponse missingHeaderResponse = new MockHttpServletResponse();
    AtomicReference<String> generatedForMissing = new AtomicReference<>();

    filter.doFilter(
        missingHeaderRequest,
        missingHeaderResponse,
        (req, res) -> generatedForMissing.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

    assertThat(UUID.fromString(generatedForMissing.get())).isNotNull();
    assertThat(missingHeaderResponse.getHeader(CorrelationIdFilter.HEADER))
        .isEqualTo(generatedForMissing.get());
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();

    MockHttpServletRequest invalidHeaderRequest =
        new MockHttpServletRequest("GET", "/payment-requests");
    invalidHeaderRequest.addHeader(CorrelationIdFilter.HEADER, "not-a-uuid");
    MockHttpServletResponse invalidHeaderResponse = new MockHttpServletResponse();
    AtomicReference<String> generatedForInvalid = new AtomicReference<>();

    filter.doFilter(
        invalidHeaderRequest,
        invalidHeaderResponse,
        (req, res) -> generatedForInvalid.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

    assertThat(UUID.fromString(generatedForInvalid.get())).isNotNull();
    assertThat(invalidHeaderResponse.getHeader(CorrelationIdFilter.HEADER))
        .isEqualTo(generatedForInvalid.get());
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }
}
