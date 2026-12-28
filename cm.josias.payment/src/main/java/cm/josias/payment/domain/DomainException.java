package cm.josias.payment.domain;

public class DomainException extends RuntimeException {

  private final ErrorCode errorCode;

  public DomainException(ErrorCode errorCode) {
    super(errorCode.description());
    this.errorCode = errorCode;
  }

  public DomainException(ErrorCode errorCode, String message) {
    super(message == null || message.isBlank() ? errorCode.description() : message);
    this.errorCode = errorCode;
  }

  public DomainException(ErrorCode errorCode, Throwable cause) {
    super(errorCode.description(), cause);
    this.errorCode = errorCode;
  }

  public ErrorCode getErrorCode() {
    return errorCode;
  }
}
