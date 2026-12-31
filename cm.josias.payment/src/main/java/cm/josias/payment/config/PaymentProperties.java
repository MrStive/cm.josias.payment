package cm.josias.payment.config;

import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
  private Requests requests = new Requests();
  private Transactions transactions = new Transactions();
  private Refunds refunds = new Refunds();
  private Providers providers = new Providers();
  private Messaging messaging = new Messaging();
  private Outbox outbox = new Outbox();
  private Observability observability = new Observability();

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
  public static class Requests {
    private long defaultExpirationHours = 24L;
    private boolean expirationSweepEnabled = true;
    private long expirationSweepDelayMs = 60000L;
    private int expirationBatchSize = 100;
  }

  @Getter
  @Setter
  public static class Transactions {
    private long mobileMoneyExpirationMinutes = 15L;
    private long cardExpirationMinutes = 30L;
    private long defaultExpirationMinutes = 30L;
  }

  @Getter
  @Setter
  public static class Refunds {
    private boolean manualEvidenceRequired = false;
  }

  @Getter
  @Setter
  public static class Providers {
    private ProviderEnvironment activeEnvironment = ProviderEnvironment.SANDBOX;
    private int connectTimeoutMs = 3000;
    private int readTimeoutMs = 8000;
    private int circuitBreakerFailureRateThreshold = 50;
    private int circuitBreakerMinimumNumberOfCalls = 4;
    private int circuitBreakerWaitDurationInOpenStateSeconds = 30;
    private int readRetryMaxAttempts = 2;
    private long readRetryWaitDurationMs = 200L;
    private Map<String, SecretMaterial> secrets = new HashMap<>();
  }

  @Getter
  @Setter
  public static class SecretMaterial {
    private String apiSecretKey = "";
    private String webhookSecretHash = "";

    @Override
    public String toString() {
      return "SecretMaterial[REDACTED]";
    }
  }

  @Getter
  @Setter
  public static class Messaging {
    private String domainEventsTopic = "payment.domain.events";
    private String inboundTopic = "payment.inbound.events";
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

  @Getter
  @Setter
  public static class Observability {
    private long metricsCacheSeconds = 5L;
  }
}
