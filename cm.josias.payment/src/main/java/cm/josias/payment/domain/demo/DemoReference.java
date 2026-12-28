package cm.josias.payment.domain.demo;

public record DemoReference(String value) {

  public static DemoReference from(String value) {
    return new DemoReference(value);
  }

  public static DemoReference fromIndex(String index) {
    return from("DEMO-%s".formatted(index));
  }
}
