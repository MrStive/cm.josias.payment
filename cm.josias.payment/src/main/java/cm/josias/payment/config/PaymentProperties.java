package cm.josias.payment.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "payment")
public class PaymentProperties {

  private List<String> supportedCurrencies = new ArrayList<>(List.of("XAF"));
  private Security security = new Security();
  private Idempotency idempotency = new Idempotency();
  private Messaging messaging = new Messaging();
  private Outbox outbox = new Outbox();

  @Getter
  @Setter
  public static class Security {
    private List<String> applicationIdClaims =
        new ArrayList<>(List.of("application_id", "azp", "client_id"));
  }

  @Getter
  @Setter
  public static class Idempotency {
    private long ttlHours = 24L;
  }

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
