package cm.josias.payment.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "payment")
public class PaymentProperties {

  private Messaging messaging = new Messaging();
  private Outbox outbox = new Outbox();

  @Getter
  @Setter
  public static class Messaging {
    private String domainEventsTopic = "payment.domain.events";
    private String inboundTopic = "payment.demo.inbound";
  }

  @Getter
  @Setter
  public static class Outbox {
    private boolean enabled = true;
    private long pollDelayMs = 1000L;
    private int maxAttempts = 10;
    private int claimLimit = 10;
    private int claimLeaseSeconds = 300;
    private int sendTimeoutSeconds = 10;
  }
}
