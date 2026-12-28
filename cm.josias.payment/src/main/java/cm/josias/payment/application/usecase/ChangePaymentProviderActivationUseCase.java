package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderId;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class ChangePaymentProviderActivationUseCase {

  private final PaymentProviderRepository providerRepository;
  private final PaymentAuditLogger auditLogger;
  private final ClientApplicationContext clientApplicationContext;
  private final Clock clock;

  public ChangePaymentProviderActivationUseCase(
      PaymentProviderRepository providerRepository,
      PaymentAuditLogger auditLogger,
      ClientApplicationContext clientApplicationContext,
      Clock clock) {
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public PaymentProviderView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    PaymentProvider provider = providerRepository.load(PaymentProviderId.of(command.providerId()));
    String previousState = provider.isActive() ? "ACTIVE" : "INACTIVE";
    Instant now = clock.instant();
    provider.changeActivation(command.active(), now);
    PaymentProvider saved = providerRepository.update(provider);
    String newState = saved.isActive() ? "ACTIVE" : "INACTIVE";

    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            null,
            PaymentEntityType.PAYMENT_PROVIDER,
            saved.getId().value().toString(),
            saved.isActive() ? "PROVIDER_ACTIVATED" : "PROVIDER_DEACTIVATED",
            clientApplicationContext.currentAuthenticatedSubject().orElse("technical-admin"),
            ActorType.TECHNICAL_ADMIN,
            previousState,
            newState,
            command.reason(),
            saved.getCode().value(),
            null,
            "code=" + saved.getCode().value() + ",environment=" + saved.getEnvironment().name(),
            now));

    return PaymentProviderMapping.toView(saved);
  }

  public record Command(UUID providerId, boolean active, @Nullable String reason) {}
}
