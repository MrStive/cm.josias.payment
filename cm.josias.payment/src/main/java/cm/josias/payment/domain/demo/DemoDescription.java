package cm.josias.payment.domain.demo;

public record DemoDescription(String value) {

  public static DemoDescription from(String value) {
    return new DemoDescription(value);
  }
}
