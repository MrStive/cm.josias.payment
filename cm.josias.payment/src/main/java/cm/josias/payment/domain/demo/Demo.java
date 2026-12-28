package cm.josias.payment.domain.demo;

import java.util.Objects;

public class Demo {

  private final DemoId id;
  private final DemoReference reference;
  private DemoName name;
  private DemoDescription description;

  private Demo(DemoId id, DemoName name, DemoReference reference, DemoDescription description) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.name = Objects.requireNonNull(name, "name must not be null");
    this.reference = Objects.requireNonNull(reference, "reference must not be null");
    this.description = Objects.requireNonNull(description, "description must not be null");
  }

  public static Demo of(
      DemoId id, DemoName name, DemoReference reference, DemoDescription description) {
    return new Demo(id, name, reference, description);
  }

  public static Demo reconstitute(
      DemoId id, DemoName name, DemoReference reference, DemoDescription description) {
    return new Demo(id, name, reference, description);
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Demo demo)) {
      return false;
    }
    return Objects.equals(id, demo.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }

  public DemoId getId() {
    return id;
  }

  public DemoName getName() {
    return name;
  }

  public DemoReference getReference() {
    return reference;
  }

  public DemoDescription getDescription() {
    return description;
  }

  public DemoCreatedEvent toCreatedEvent() {
    return new DemoCreatedEvent(this.id, this.name, this.reference, this.description);
  }

  public DemoDeletedEvent toDeletedEvent() {
    return new DemoDeletedEvent(this.id);
  }

  public DemoUpdatedEvent update(DemoName name, DemoDescription description) {
    this.name = Objects.requireNonNull(name, "name must not be null");
    this.description = Objects.requireNonNull(description, "description must not be null");
    return new DemoUpdatedEvent(this.id, this.name, this.reference, this.description);
  }

  public void sync(DemoName name, DemoDescription description) {
    this.name = Objects.requireNonNull(name, "name must not be null");
    this.description = Objects.requireNonNull(description, "description must not be null");
  }
}
