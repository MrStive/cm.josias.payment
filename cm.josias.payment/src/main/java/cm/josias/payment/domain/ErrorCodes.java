package cm.josias.payment.domain;

public enum ErrorCodes implements ErrorCode {
  PAYMENT_400_001("PAYMENT-400-001", "DOMAIN RULE VIOLATION"),
  PAYMENT_404_000("PAYMENT-404-000", "DEMO NOT FOUND"),
  PAYMENT_404_001("PAYMENT-404-001", "RESOURCE NOT FOUND"),
  PAYMENT_409_000("PAYMENT-409-000", "DEMO NAME ALREADY EXISTS"),
  PAYMENT_500_001("PAYMENT-500-001", "INTERNAL SERVER ERROR");

  private final String value;
  private final String description;

  ErrorCodes(String value, String description) {
    this.value = value;
    this.description = description;
  }

  @Override
  public String value() {
    return value;
  }

  @Override
  public String description() {
    return description;
  }
}
