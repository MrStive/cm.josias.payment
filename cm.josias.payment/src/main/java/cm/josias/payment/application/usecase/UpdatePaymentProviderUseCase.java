package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class UpdatePaymentProviderUseCase {

  private final PaymentProviderRepository providerRepository;
  private final SupportedCurrencies supportedCurrencies;
  private final PaymentAuditLogger auditLogger;
  private final ClientApplicationContext clientApplicationContext;
  private final Clock clock;

  public UpdatePaymentProviderUseCase(
      PaymentProviderRepository providerRepository,
      SupportedCurrencies supportedCurrencies,
      PaymentAuditLogger auditLogger,
      ClientApplicationContext clientApplicationContext,
      Clock clock) {
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.supportedCurrencies = Objects.requireNonNull(supportedCurrencies, "supportedCurrencies");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  public PaymentProviderView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    PaymentProvider provider = providerRepository.load(PaymentProviderId.of(command.providerId()));
    ProviderAuthMechanism authMechanism =
        PaymentProviderMapping.parseAuthMechanism(command.authMechanism());
    Set<PaymentMethod> methods = PaymentProviderMapping.parseMethods(command.supportedMethods());
    Set<CurrencyCode> currencies =
        PaymentProviderMapping.parseCurrencies(command.supportedCurrencies());
    currencies.forEach(supportedCurrencies::requireSupported);

    Instant now = clock.instant();
    provider.updateConfiguration(
        command.name(),
        command.baseUrl(),
        command.configurationReference(),
        authMechanism,
        methods,
        currencies,
        command.supportsRefund(),
        command.supportsStatusCheck(),
        command.supportsSubaccountSplit(),
        command.minAmount(),
        command.maxAmount(),
        now);
    PaymentProvider saved = providerRepository.update(provider);

    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            null,
            PaymentEntityType.PAYMENT_PROVIDER,
            saved.getId().value().toString(),
            "PROVIDER_UPDATED",
            clientApplicationContext.currentAuthenticatedSubject().orElse("technical-admin"),
            ActorType.TECHNICAL_ADMIN,
            saved.isActive() ? "ACTIVE" : "INACTIVE",
            saved.isActive() ? "ACTIVE" : "INACTIVE",
            command.reason(),
            saved.getCode().value(),
            null,
            "code=" + saved.getCode().value() + ",environment=" + saved.getEnvironment().name(),
            now));

    return PaymentProviderMapping.toView(saved);
  }

  public record Command(
      UUID providerId,
      String name,
      String baseUrl,
      String configurationReference,
      String authMechanism,
      List<String> supportedMethods,
      List<String> supportedCurrencies,
      boolean supportsRefund,
      boolean supportsStatusCheck,
      boolean supportsSubaccountSplit,
      @Nullable BigDecimal minAmount,
      @Nullable BigDecimal maxAmount,
      @Nullable String reason) {}
}
