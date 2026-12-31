package cm.josias.payment.adapter.rest.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCode;
import cm.josias.payment.domain.request.DuplicatePaymentRequestException;
import cm.josias.payment.domain.request.PaymentRequestNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class ApiExceptionHandlerTest {

  private final ApiExceptionHandler handler = new ApiExceptionHandler();

  @AfterEach
  void clearMdc() {
    MDC.clear();
  }

  @Test
  void shouldMapPaymentRequestNotFoundTo404WithTraceId() {
    MDC.put("traceId", "trace-404");
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/payment-requests/123");

    ResponseEntity<ApiError> response =
        handler.handleDomainException(new PaymentRequestNotFoundException(), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-404-004");
    assertThat(response.getBody().path()).isEqualTo("/payment-requests/123");
    assertThat(response.getBody().traceId()).isEqualTo("trace-404");
  }

  @Test
  void shouldMapDuplicatePaymentRequestTo409() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/payment-requests");
    request.addHeader("X-Request-Id", "req-409");

    ResponseEntity<ApiError> response =
        handler.handleDomainException(new DuplicatePaymentRequestException(), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-409-005");
    assertThat(response.getBody().traceId()).isEqualTo("req-409");
  }

  @Test
  void shouldDeriveHttpStatusFromGenericDomainExceptionCode() {
    ErrorCode customCode =
        new ErrorCode() {
          @Override
          public String value() {
            return "PAYMENT-422-003";
          }

          @Override
          public String description() {
            return "request expired";
          }
        };
    DomainException exception = new DomainException(customCode);
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/payment-requests/123");

    ResponseEntity<ApiError> response = handler.handleDomainException(exception, request);

    assertThat(response.getStatusCode().value()).isEqualTo(422);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-422-003");
  }

  @Test
  void shouldMapIllegalArgumentTo400() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/payment-requests");

    ResponseEntity<ApiError> response =
        handler.handleIllegalArgument(new IllegalArgumentException("bad input"), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-400-VALIDATION");
    assertThat(response.getBody().message()).isEqualTo("bad input");
  }

  @Test
  void shouldMapNoResourceFoundTo404() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/unknown");
    NoResourceFoundException exception = mock(NoResourceFoundException.class);

    ResponseEntity<ApiError> response = handler.handleNoResourceFoundException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-404-001");
  }

  @Test
  void shouldPreserveExplicitHeadersAndFallbackToCorrelationIdFromMdc() {
    MockHttpServletRequest requestIdRequest =
        new MockHttpServletRequest("GET", "/payment-requests");
    requestIdRequest.addHeader("X-Request-Id", "req-explicit");
    MDC.put(CorrelationIdFilter.MDC_KEY, "corr-generated");

    ResponseEntity<ApiError> requestIdResponse =
        handler.handleIllegalArgument(new IllegalArgumentException("bad"), requestIdRequest);
    assertThat(requestIdResponse.getBody()).isNotNull();
    assertThat(requestIdResponse.getBody().traceId()).isEqualTo("req-explicit");

    MockHttpServletRequest corrHeaderRequest =
        new MockHttpServletRequest("GET", "/payment-requests");
    corrHeaderRequest.addHeader(CorrelationIdFilter.HEADER, "corr-from-header");
    corrHeaderRequest.addHeader("X-Request-Id", "req-ignored");

    ResponseEntity<ApiError> corrHeaderResponse =
        handler.handleIllegalArgument(new IllegalArgumentException("bad"), corrHeaderRequest);
    assertThat(corrHeaderResponse.getBody()).isNotNull();
    assertThat(corrHeaderResponse.getBody().traceId()).isEqualTo("corr-from-header");

    MockHttpServletRequest mdcFallbackRequest =
        new MockHttpServletRequest("GET", "/payment-requests");

    ResponseEntity<ApiError> mdcFallbackResponse =
        handler.handleIllegalArgument(new IllegalArgumentException("bad"), mdcFallbackRequest);
    assertThat(mdcFallbackResponse.getBody()).isNotNull();
    assertThat(mdcFallbackResponse.getBody().traceId()).isEqualTo("corr-generated");
  }

  @Test
  void shouldMapUnhandledExceptionTo500WithoutLeakingDetails() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/payment-requests");

    ResponseEntity<ApiError> response =
        handler.handleUnhandledException(
            new IllegalStateException("secret database password"), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-500-001");
    assertThat(response.getBody().message()).doesNotContain("secret");
  }
}
