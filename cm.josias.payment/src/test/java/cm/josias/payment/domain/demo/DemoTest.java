package cm.josias.payment.domain.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.domain.ErrorCodes;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DemoTest {

  private static final DemoId ID =
      DemoId.from(UUID.fromString("11111111-1111-4111-8111-111111111111"));
  private static final DemoId OTHER_ID =
      DemoId.from(UUID.fromString("22222222-2222-4222-8222-222222222222"));

  @Test
  void ofAndReconstitutePreserveAllFieldsAndIdentityEquality() {
    Demo created =
        Demo.of(
            ID,
            DemoName.from("initial"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("initial description"));
    Demo reconstituted =
        Demo.reconstitute(
            ID,
            DemoName.from("different"),
            DemoReference.from("DEMO-OTHER999"),
            DemoDescription.from("other description"));
    Demo other =
        Demo.of(
            OTHER_ID,
            DemoName.from("initial"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("initial description"));

    assertThat(created).isEqualTo(reconstituted).hasSameHashCodeAs(reconstituted);
    assertThat(created).isNotEqualTo(other);
    assertThat(reconstituted.getId()).isEqualTo(ID);
    assertThat(reconstituted.getName().value()).isEqualTo("different");
    assertThat(reconstituted.getReference().value()).isEqualTo("DEMO-OTHER999");
    assertThat(reconstituted.getDescription().value()).isEqualTo("other description");
  }

  @Test
  void ofRejectsNullComponents() {
    var name = DemoName.from("name");
    var reference = DemoReference.from("DEMO-ABC12345");
    var description = DemoDescription.from("description");

    assertThatThrownBy(() -> Demo.of(null, name, reference, description))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> Demo.of(ID, null, reference, description))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> Demo.of(ID, name, null, description))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> Demo.of(ID, name, reference, null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void updateMutatesNameAndDescriptionAndKeepsReference() {
    Demo demo =
        Demo.of(
            ID,
            DemoName.from("initial"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("initial description"));

    DemoUpdatedEvent event =
        demo.update(DemoName.from("updated"), DemoDescription.from("updated description"));

    assertThat(demo.getName().value()).isEqualTo("updated");
    assertThat(demo.getDescription().value()).isEqualTo("updated description");
    assertThat(demo.getReference().value()).isEqualTo("DEMO-ABC12345");
    assertThat(event.id()).isEqualTo(ID);
    assertThat(event.name().value()).isEqualTo("updated");
    assertThat(event.reference().value()).isEqualTo("DEMO-ABC12345");
    assertThat(event.description().value()).isEqualTo("updated description");
  }

  @Test
  void updateRejectsNullNameOrDescription() {
    Demo demo =
        Demo.of(
            ID,
            DemoName.from("initial"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("initial description"));

    assertThatThrownBy(() -> demo.update(null, DemoDescription.from("desc")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> demo.update(DemoName.from("name"), null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void syncMutatesProjectionWithoutProducingAnEventAndRejectsNulls() {
    Demo demo =
        Demo.of(
            ID,
            DemoName.from("initial"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("initial description"));

    demo.sync(DemoName.from("synced"), DemoDescription.from("synced description"));

    assertThat(demo.getName().value()).isEqualTo("synced");
    assertThat(demo.getDescription().value()).isEqualTo("synced description");
    assertThat(demo.getReference().value()).isEqualTo("DEMO-ABC12345");

    assertThatThrownBy(() -> demo.sync(null, DemoDescription.from("desc")))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> demo.sync(DemoName.from("name"), null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void toCreatedAndDeletedEventsCarryIdentity() {
    Demo demo =
        Demo.of(
            ID,
            DemoName.from("name"),
            DemoReference.from("DEMO-ABC12345"),
            DemoDescription.from("description"));

    DemoCreatedEvent created = demo.toCreatedEvent();
    DemoDeletedEvent deleted = demo.toDeletedEvent();

    assertThat(created.id()).isEqualTo(ID);
    assertThat(created.name().value()).isEqualTo("name");
    assertThat(created.reference().value()).isEqualTo("DEMO-ABC12345");
    assertThat(created.description().value()).isEqualTo("description");
    assertThat(deleted.id()).isEqualTo(ID);
  }

  @Test
  void valueObjectsAndDomainExceptionsMatchExpectedInvariants() {
    assertThatThrownBy(() -> DemoName.from(null)).isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> DemoName.from("   ")).isInstanceOf(IllegalArgumentException.class);
    assertThat(DemoReference.fromIndex("ABC12345").value()).isEqualTo("DEMO-ABC12345");
    assertThat(DemoDescription.from(null).value()).isNull();
    assertThat(DemoId.generate().value()).isNotNull();

    var notFound = new DemoNotFoundException();
    var alreadyExists = new DemoAlreadyExistsException();
    assertThat(notFound.getErrorCode()).isEqualTo(ErrorCodes.PAYMENT_404_000);
    assertThat(notFound.getErrorCode().value()).isEqualTo("PAYMENT-404-000");
    assertThat(notFound.getMessage()).isEqualTo(ErrorCodes.PAYMENT_404_000.description());
    assertThat(alreadyExists.getErrorCode()).isEqualTo(ErrorCodes.PAYMENT_409_000);
    assertThat(alreadyExists.getErrorCode().value()).isEqualTo("PAYMENT-409-000");
    assertThat(alreadyExists.getMessage()).isEqualTo(ErrorCodes.PAYMENT_409_000.description());
  }
}
