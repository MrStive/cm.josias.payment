package cm.josias.payment.application.views;

import java.util.UUID;

/** Read projection of the technical Demo smoke slice. */
public interface DemoView {

  UUID getDemoId();

  String getName();

  String getReference();

  String getDescription();

  static DemoView of(UUID demoId, String name, String reference, String description) {
    return new DemoView() {
      @Override
      public UUID getDemoId() {
        return demoId;
      }

      @Override
      public String getName() {
        return name;
      }

      @Override
      public String getReference() {
        return reference;
      }

      @Override
      public String getDescription() {
        return description;
      }
    };
  }
}
