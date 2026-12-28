package cm.josias.payment.adapter.rest.inbound;

import cm.josias.payment.domain.DomainException;
import cm.josias.payment.domain.demo.DemoAlreadyExistsException;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {
  private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
  private static final String ERROR_PREFIX = "PAYMENT-";
  private static final String VALIDATION_ERROR_CODE = "PAYMENT-400-VALIDATION";
  private static final String DOMAIN_ERROR_CODE = "PAYMENT-400-001";
  private static final String RESOURCE_NOT_FOUND_ERROR_CODE = "PAYMENT-404-001";
  private static final String INTERNAL_ERROR_CODE = "PAYMENT-500-001";

  @ExceptionHandler(DemoNotFoundException.class)
  public ResponseEntity<ApiError> handleDemoNotFound(
      DemoNotFoundException exception, HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(buildError(exception.getErrorCode().value(), exception.getMessage(), request));
  }

  @ExceptionHandler(DemoAlreadyExistsException.class)
  public ResponseEntity<ApiError> handleDemoAlreadyExists(
      DemoAlreadyExistsException exception, HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(buildError(exception.getErrorCode().value(), exception.getMessage(), request));
  }

  @ExceptionHandler(DomainException.class)
  public ResponseEntity<ApiError> handleDomainException(
      DomainException exception, HttpServletRequest request) {
    String code =
        Optional.ofNullable(exception.getErrorCode())
            .map(errorCode -> errorCode.value())
            .filter(value -> !value.isBlank())
            .orElse(DOMAIN_ERROR_CODE);
    return ResponseEntity.status(statusFor(code))
        .body(buildError(code, exception.getMessage(), request));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ApiError> handleIllegalArgument(
      IllegalArgumentException exception, HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(VALIDATION_ERROR_CODE, exception.getMessage(), request));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> handleValidationException(
      MethodArgumentNotValidException exception, HttpServletRequest request) {
    String message =
        exception.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(fieldError -> fieldError.getField() + " " + fieldError.getDefaultMessage())
            .orElse("request validation failed");
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(VALIDATION_ERROR_CODE, message, request));
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  public ResponseEntity<ApiError> handleHandlerMethodValidation(
      HandlerMethodValidationException exception, HttpServletRequest request) {
    String message =
        exception.getParameterValidationResults().stream()
            .findFirst()
            .map(result -> result.getMethodParameter().getParameterName() + " is invalid")
            .orElse("request validation failed");
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(VALIDATION_ERROR_CODE, message, request));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ApiError> handleConstraintViolationException(
      ConstraintViolationException exception, HttpServletRequest request) {
    String message =
        exception.getConstraintViolations().stream()
            .findFirst()
            .map(violation -> violation.getPropertyPath() + " " + violation.getMessage())
            .orElse("request validation failed");
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(VALIDATION_ERROR_CODE, message, request));
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ApiError> handleTypeMismatch(
      MethodArgumentTypeMismatchException exception, HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(
            buildError(
                VALIDATION_ERROR_CODE, exception.getName() + " has an invalid value", request));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ApiError> handleUnreadableMessage(
      HttpMessageNotReadableException exception, HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST)
        .body(buildError(VALIDATION_ERROR_CODE, "request body is invalid", request));
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ApiError> handleNoResourceFoundException(
      NoResourceFoundException exception, HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(buildError(RESOURCE_NOT_FOUND_ERROR_CODE, "resource not found", request));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiError> handleUnhandledException(
      Exception exception, HttpServletRequest request) {
    LOGGER.error("Unhandled exception for path {}", request.getRequestURI(), exception);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(buildError(INTERNAL_ERROR_CODE, "internal server error", request));
  }

  private ApiError buildError(String code, String message, HttpServletRequest request) {
    return new ApiError(
        code, message, Instant.now(), request.getRequestURI(), resolveTraceId(request));
  }

  private HttpStatus statusFor(String code) {
    if (code != null && code.matches(ERROR_PREFIX + "[0-9]{3}-[0-9]{3}")) {
      try {
        return HttpStatus.valueOf(
            Integer.parseInt(code.substring(ERROR_PREFIX.length(), ERROR_PREFIX.length() + 3)));
      } catch (IllegalArgumentException exception) {
        return HttpStatus.BAD_REQUEST;
      }
    }
    return HttpStatus.BAD_REQUEST;
  }

  private String resolveTraceId(HttpServletRequest request) {
    return Optional.ofNullable(MDC.get("traceId"))
        .filter(value -> !value.isBlank())
        .or(
            () ->
                Optional.ofNullable(request.getHeader(CorrelationIdFilter.HEADER))
                    .filter(value -> !value.isBlank()))
        .or(
            () ->
                Optional.ofNullable(request.getHeader("X-Request-Id"))
                    .filter(value -> !value.isBlank()))
        .or(
            () ->
                Optional.ofNullable(MDC.get(CorrelationIdFilter.MDC_KEY))
                    .filter(value -> !value.isBlank()))
        .or(() -> Optional.ofNullable(request.getRequestId()).filter(value -> !value.isBlank()))
        .orElse(UUID.randomUUID().toString());
  }
}
