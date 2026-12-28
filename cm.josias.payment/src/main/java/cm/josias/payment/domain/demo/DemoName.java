package cm.josias.payment.domain.demo;

import java.util.Objects;

public record DemoName(String value) {

  public DemoName {
    Objects.requireNonNull(value, "name must not be null");
    if (value.isBlank()) {
      throw new IllegalArgumentException("name must not be blank");
    }
  }

  public static DemoName from(String value) {
    return new DemoName(value);
  }
}
