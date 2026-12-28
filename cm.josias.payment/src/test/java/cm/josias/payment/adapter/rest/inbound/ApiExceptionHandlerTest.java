package cm.josias.payment.adapter.rest.inbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.ErrorCode;
import cm.josias.payment.domain.demo.DemoAlreadyExistsException;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpMethod;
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
  void shouldMapDemoNotFoundTo404WithPaymentCodeAndTraceId() {
    MDC.put("traceId", "trace-404");
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/demos/123");

    ResponseEntity<ApiError> response =
        handler.handleDemoNotFound(new DemoNotFoundException(), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-404-000");
    assertThat(response.getBody().path()).isEqualTo("/demos/123");
    assertThat(response.getBody().traceId()).isEqualTo("trace-404");
    assertThat(response.getBody().timestamp()).isNotNull();
  }

  @Test
  void shouldMapDemoAlreadyExistsTo409() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/demos");
    request.addHeader("X-Request-Id", "req-409");

    ResponseEntity<ApiError> response =
        handler.handleDemoAlreadyExists(new DemoAlreadyExistsException(), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-409-000");
    assertThat(response.getBody().traceId()).isEqualTo("req-409");
  }

  @Test
  void shouldDeriveHttpStatusFromGenericDomainExceptionCode() {
    ErrorCode customCode =
        new ErrorCode() {
          @Override
          public String value() {
            return "PAYMENT-422-007";
          }

          @Override
          public String description() {
            return "invalid state";
          }
        };
    DomainException exception = new DomainException(customCode);
    MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/demos/123");

    ResponseEntity<ApiError> response = handler.handleDomainException(exception, request);

    assertThat(response.getStatusCode().value()).isEqualTo(422);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-422-007");
  }

  @Test
  void shouldMapIllegalArgumentTo400() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/demos");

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
    assertThat(HttpMethod.GET).isNotNull();

    ResponseEntity<ApiError> response = handler.handleNoResourceFoundException(exception, request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-404-001");
    assertThat(response.getBody().message()).isEqualTo("resource not found");
  }

  @Test
  void shouldPreserveExplicitHeadersAndFallbackToCorrelationIdFromMdc() {
    MockHttpServletRequest requestIdRequest = new MockHttpServletRequest("GET", "/demos");
    requestIdRequest.addHeader("X-Request-Id", "req-explicit");
    MDC.put(CorrelationIdFilter.MDC_KEY, "corr-generated");

    ResponseEntity<ApiError> requestIdResponse =
        handler.handleIllegalArgument(new IllegalArgumentException("bad"), requestIdRequest);
    assertThat(requestIdResponse.getBody()).isNotNull();
    assertThat(requestIdResponse.getBody().traceId()).isEqualTo("req-explicit");

    MockHttpServletRequest corrHeaderRequest = new MockHttpServletRequest("GET", "/demos");
    corrHeaderRequest.addHeader(CorrelationIdFilter.HEADER, "corr-from-header");
    corrHeaderRequest.addHeader("X-Request-Id", "req-ignored");

    ResponseEntity<ApiError> corrHeaderResponse =
        handler.handleIllegalArgument(new IllegalArgumentException("bad"), corrHeaderRequest);
    assertThat(corrHeaderResponse.getBody()).isNotNull();
    assertThat(corrHeaderResponse.getBody().traceId()).isEqualTo("corr-from-header");

    MockHttpServletRequest mdcFallbackRequest = new MockHttpServletRequest("GET", "/demos");

    ResponseEntity<ApiError> mdcFallbackResponse =
        handler.handleIllegalArgument(new IllegalArgumentException("bad"), mdcFallbackRequest);
    assertThat(mdcFallbackResponse.getBody()).isNotNull();
    assertThat(mdcFallbackResponse.getBody().traceId()).isEqualTo("corr-generated");
  }

  @Test
  void shouldMapUnhandledExceptionTo500WithoutLeakingDetails() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/demos");

    ResponseEntity<ApiError> response =
        handler.handleUnhandledException(
            new IllegalStateException("secret database password"), request);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().code()).isEqualTo("PAYMENT-500-001");
    assertThat(response.getBody().message()).isEqualTo("internal server error");
    assertThat(response.getBody().message()).doesNotContain("secret");
  }
}
