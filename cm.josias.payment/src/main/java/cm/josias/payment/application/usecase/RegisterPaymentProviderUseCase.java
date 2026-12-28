package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.usecase.support.IdempotentOperationExecutor;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.common.SupportedCurrencies;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderAlreadyExistsException;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.provider.ProviderType;
import cm.josias.payment.domain.provider.UnsupportedProviderConnectorException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

@TransactionalUseCase
public class RegisterPaymentProviderUseCase {

  private static final ApplicationId ADMIN_IDEMPOTENCY_SCOPE = ApplicationId.of("SYSTEM-ADMIN");
  private static final String OPERATION = "REGISTER_PROVIDER";

  private final PaymentProviderRepository providerRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final SupportedCurrencies supportedCurrencies;
  private final PaymentAuditLogger auditLogger;
  private final ClientApplicationContext clientApplicationContext;
  private final IdempotentOperationExecutor idempotentExecutor;
  private final Clock clock;
  private final Function<PaymentProviderView, String> viewSerializer;
  private final Function<String, PaymentProviderView> viewDeserializer;

  public RegisterPaymentProviderUseCase(
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      SupportedCurrencies supportedCurrencies,
      PaymentAuditLogger auditLogger,
      ClientApplicationContext clientApplicationContext,
      IdempotentOperationExecutor idempotentExecutor,
      Clock clock,
      Function<PaymentProviderView, String> viewSerializer,
      Function<String, PaymentProviderView> viewDeserializer) {
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.supportedCurrencies = Objects.requireNonNull(supportedCurrencies, "supportedCurrencies");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.idempotentExecutor = Objects.requireNonNull(idempotentExecutor, "idempotentExecutor");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.viewSerializer = Objects.requireNonNull(viewSerializer, "viewSerializer");
    this.viewDeserializer = Objects.requireNonNull(viewDeserializer, "viewDeserializer");
  }

  public PaymentProviderView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    IdempotencyKey idempotencyKey = IdempotencyKey.of(command.idempotencyKey());
    String requestHash = hashCommand(command);

    return idempotentExecutor.execute(
        ADMIN_IDEMPOTENCY_SCOPE,
        OPERATION,
        idempotencyKey,
        requestHash,
        () -> register(command),
        viewSerializer,
        viewDeserializer);
  }

  private IdempotentOperationExecutor.ExecutionOutcome<PaymentProviderView> register(
      Command command) {
    ProviderCode code = ProviderCode.of(command.code());
    ProviderEnvironment environment =
        PaymentProviderMapping.parseEnvironment(command.environment());
    ProviderType providerType = PaymentProviderMapping.parseProviderType(command.providerType());
    ProviderAuthMechanism authMechanism =
        PaymentProviderMapping.parseAuthMechanism(command.authMechanism());
    Set<PaymentMethod> methods = PaymentProviderMapping.parseMethods(command.supportedMethods());
    Set<CurrencyCode> currencies =
        PaymentProviderMapping.parseCurrencies(command.supportedCurrencies());
    currencies.forEach(supportedCurrencies::requireSupported);

    if (!gatewayRegistry.isRegistered(code)) {
      throw new UnsupportedProviderConnectorException(
          "no connector registered for provider code: " + code.value());
    }

    Instant now = clock.instant();
    PaymentProvider provider =
        PaymentProvider.create(
            PaymentProviderId.of(UUID.randomUUID()),
            code,
            command.name(),
            providerType,
            environment,
            command.active(),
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
    if (providerRepository.existsByCodeAndEnvironment(code, environment)) {
      throw new PaymentProviderAlreadyExistsException();
    }
    providerRepository.insert(provider);

    auditLogger.log(
        new PaymentAuditEntry(
            UUID.randomUUID(),
            null,
            PaymentEntityType.PAYMENT_PROVIDER,
            provider.getId().value().toString(),
            "PROVIDER_REGISTERED",
            clientApplicationContext.currentAuthenticatedSubject().orElse("technical-admin"),
            ActorType.TECHNICAL_ADMIN,
            null,
            provider.isActive() ? "ACTIVE" : "INACTIVE",
            "provider registered for " + environment.name(),
            code.value(),
            null,
            "code=" + code.value() + ",environment=" + environment.name(),
            now));

    PaymentProviderView view = PaymentProviderMapping.toView(provider);
    return new IdempotentOperationExecutor.ExecutionOutcome<>(view.id().toString(), view);
  }

  private static String hashCommand(Command command) {
    String methods =
        command.supportedMethods() == null
            ? null
            : String.join(",", command.supportedMethods().stream().sorted().toList());
    String currencies =
        command.supportedCurrencies() == null
            ? null
            : String.join(",", command.supportedCurrencies().stream().sorted().toList());
    return RequestPayloadHasher.sha256Of(
        command.code(),
        command.name(),
        command.providerType(),
        command.environment(),
        command.baseUrl(),
        command.configurationReference(),
        command.authMechanism(),
        methods,
        currencies,
        Boolean.toString(command.active()),
        Boolean.toString(command.supportsRefund()),
        Boolean.toString(command.supportsStatusCheck()),
        Boolean.toString(command.supportsSubaccountSplit()),
        command.minAmount() == null
            ? null
            : command.minAmount().stripTrailingZeros().toPlainString(),
        command.maxAmount() == null
            ? null
            : command.maxAmount().stripTrailingZeros().toPlainString());
  }

  public record Command(
      String idempotencyKey,
      String code,
      String name,
      String providerType,
      String environment,
      String baseUrl,
      String configurationReference,
      String authMechanism,
      List<String> supportedMethods,
      List<String> supportedCurrencies,
      boolean active,
      boolean supportsRefund,
      boolean supportsStatusCheck,
      boolean supportsSubaccountSplit,
      @Nullable BigDecimal minAmount,
      @Nullable BigDecimal maxAmount) {}
}
