package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.DomainEventPublisher;
import cm.josias.payment.application.outbound.IdempotencyStore;
import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.outbound.PaymentRequestRepository;
import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.outbound.PaymentTransactionRepository;
import cm.josias.payment.application.outbound.ReferenceGenerator;
import cm.josias.payment.application.outbound.TransactionRunner;
import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.PaymentProviderGatewayRegistry;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderErrorCategory;
import cm.josias.payment.application.outbound.provider.ProviderInitCommand;
import cm.josias.payment.application.outbound.provider.ProviderInitResult;
import cm.josias.payment.application.outbound.provider.ProviderNormalizedError;
import cm.josias.payment.application.outbound.provider.ProviderSecretResolver;
import cm.josias.payment.application.usecase.support.RequestPayloadHasher;
import cm.josias.payment.application.views.PaymentTransactionView;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ActorType;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.IdempotencyKey;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.history.PaymentStatusChange;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderUnavailableException;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.request.InvalidPaymentRequestStateException;
import cm.josias.payment.domain.request.PaymentRequest;
import cm.josias.payment.domain.request.PaymentRequestId;
import cm.josias.payment.domain.request.PaymentRequestStatus;
import cm.josias.payment.domain.transaction.PaymentFailedEvent;
import cm.josias.payment.domain.transaction.PaymentTransaction;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import cm.josias.payment.domain.transaction.TransactionStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Initiates an electronic payment using strict two-phase transactions (never holds a DB transaction
 * open across a remote provider HTTP call).
 */
public class InitiateElectronicPaymentUseCase {

  private static final String OPERATION = "INITIATE_TRANSACTION";

  private final PaymentRequestRepository requestRepository;
  private final PaymentTransactionRepository transactionRepository;
  private final PaymentProviderRepository providerRepository;
  private final PaymentProviderGatewayRegistry gatewayRegistry;
  private final ProviderSecretResolver secretResolver;
  private final PaymentStatusHistoryRepository statusHistoryRepository;
  private final PaymentAuditLogger auditLogger;
  private final DomainEventPublisher domainEventPublisher;
  private final ClientApplicationContext clientApplicationContext;
  private final IdempotencyStore idempotencyStore;
  private final ReferenceGenerator referenceGenerator;
  private final TransactionRunner transactionRunner;
  private final ProviderEnvironment activeEnvironment;
  private final Duration idempotencyTtl;
  private final Duration mobileMoneyExpiration;
  private final Duration cardExpiration;
  private final Duration defaultExpiration;
  private final Clock clock;
  private final Function<PaymentTransactionView, String> viewSerializer;
  private final Function<String, PaymentTransactionView> viewDeserializer;

  public InitiateElectronicPaymentUseCase(
      PaymentRequestRepository requestRepository,
      PaymentTransactionRepository transactionRepository,
      PaymentProviderRepository providerRepository,
      PaymentProviderGatewayRegistry gatewayRegistry,
      ProviderSecretResolver secretResolver,
      PaymentStatusHistoryRepository statusHistoryRepository,
      PaymentAuditLogger auditLogger,
      DomainEventPublisher domainEventPublisher,
      ClientApplicationContext clientApplicationContext,
      IdempotencyStore idempotencyStore,
      ReferenceGenerator referenceGenerator,
      TransactionRunner transactionRunner,
      ProviderEnvironment activeEnvironment,
      Duration idempotencyTtl,
      Duration mobileMoneyExpiration,
      Duration cardExpiration,
      Duration defaultExpiration,
      Clock clock,
      Function<PaymentTransactionView, String> viewSerializer,
      Function<String, PaymentTransactionView> viewDeserializer) {
    this.requestRepository = Objects.requireNonNull(requestRepository, "requestRepository");
    this.transactionRepository =
        Objects.requireNonNull(transactionRepository, "transactionRepository");
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
    this.gatewayRegistry = Objects.requireNonNull(gatewayRegistry, "gatewayRegistry");
    this.secretResolver = Objects.requireNonNull(secretResolver, "secretResolver");
    this.statusHistoryRepository =
        Objects.requireNonNull(statusHistoryRepository, "statusHistoryRepository");
    this.auditLogger = Objects.requireNonNull(auditLogger, "auditLogger");
    this.domainEventPublisher =
        Objects.requireNonNull(domainEventPublisher, "domainEventPublisher");
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.idempotencyStore = Objects.requireNonNull(idempotencyStore, "idempotencyStore");
    this.referenceGenerator = Objects.requireNonNull(referenceGenerator, "referenceGenerator");
    this.transactionRunner = Objects.requireNonNull(transactionRunner, "transactionRunner");
    this.activeEnvironment = Objects.requireNonNull(activeEnvironment, "activeEnvironment");
    this.idempotencyTtl = Objects.requireNonNull(idempotencyTtl, "idempotencyTtl");
    this.mobileMoneyExpiration =
        Objects.requireNonNull(mobileMoneyExpiration, "mobileMoneyExpiration");
    this.cardExpiration = Objects.requireNonNull(cardExpiration, "cardExpiration");
    this.defaultExpiration = Objects.requireNonNull(defaultExpiration, "defaultExpiration");
    this.clock = Objects.requireNonNull(clock, "clock");
    this.viewSerializer = Objects.requireNonNull(viewSerializer, "viewSerializer");
    this.viewDeserializer = Objects.requireNonNull(viewDeserializer, "viewDeserializer");
  }

  public PaymentTransactionView execute(Command command) {
    Objects.requireNonNull(command, "command must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    IdempotencyKey idempotencyKey = IdempotencyKey.of(command.idempotencyKey());
    PaymentMethod paymentMethod =
        PaymentTransactionMapping.parseElectronicMethod(command.paymentMethod());
    ProviderCode requestedProvider =
        (command.providerCode() == null || command.providerCode().isBlank())
            ? null
            : ProviderCode.of(command.providerCode());
    String requestHash = hashCommand(command);
    String actor =
        clientApplicationContext.currentAuthenticatedSubject().orElse(applicationId.value());

    // Phase 1 (short TX): claim idempotency, validate request & provider, persist INITIATED.
    PhaseOneOutcome phaseOne =
        transactionRunner.executeInTransaction(
            () -> {
              Instant now = clock.instant();
              IdempotencyStore.ClaimOutcome claim =
                  idempotencyStore.claimOrLoad(
                      applicationId,
                      OPERATION,
                      idempotencyKey,
                      requestHash,
                      now,
                      now.plus(idempotencyTtl));
              if (claim instanceof IdempotencyStore.ClaimOutcome.Replay replay) {
                return PhaseOneOutcome.replay(viewDeserializer.apply(replay.responsePayload()));
              }

              PaymentRequest request =
                  requestRepository.loadForApplication(
                      PaymentRequestId.of(command.requestId()), applicationId);
              request.ensureUsableForNewAttempt(now);
              if (transactionRepository.existsInFlightForRequest(request.getId())) {
                throw new InvalidPaymentRequestStateException(
                    "an in-flight transaction already exists for this payment request");
              }

              PaymentProvider provider =
                  selectOperationalProvider(request, paymentMethod, requestedProvider);

              PaymentTransaction transaction =
                  PaymentTransaction.initiate(
                      PaymentTransactionId.of(UUID.randomUUID()),
                      request.getId(),
                      applicationId,
                      referenceGenerator.generateTransactionReference(),
                      provider.getCode(),
                      provider.getEnvironment(),
                      paymentMethod,
                      request.getAmount(),
                      now,
                      now.plus(expirationFor(paymentMethod)));

              request.markProcessing(now);
              transactionRepository.insert(transaction);
              requestRepository.update(request);

              statusHistoryRepository.append(
                  new PaymentStatusChange(
                      UUID.randomUUID(),
                      applicationId,
                      PaymentEntityType.PAYMENT_TRANSACTION,
                      transaction.getId().value().toString(),
                      null,
                      TransactionStatus.INITIATED.name(),
                      "CLIENT_API",
                      null,
                      "electronic payment attempt initiated",
                      actor,
                      now));
              statusHistoryRepository.append(
                  new PaymentStatusChange(
                      UUID.randomUUID(),
                      applicationId,
                      PaymentEntityType.PAYMENT_REQUEST,
                      request.getId().value().toString(),
                      PaymentRequestStatus.OPEN.name(),
                      PaymentRequestStatus.PROCESSING.name(),
                      "TRANSACTION_INIT",
                      null,
                      "attempt " + transaction.getInternalReference(),
                      actor,
                      now));
              auditLogger.log(
                  new PaymentAuditEntry(
                      UUID.randomUUID(),
                      applicationId,
                      PaymentEntityType.PAYMENT_TRANSACTION,
                      transaction.getId().value().toString(),
                      "TRANSACTION_INITIATED",
                      actor,
                      ActorType.CLIENT_APPLICATION,
                      null,
                      TransactionStatus.INITIATED.name(),
                      null,
                      provider.getCode().value(),
                      null,
                      "method=" + paymentMethod.name(),
                      now));

              Map<String, String> metadata = new LinkedHashMap<>();
              metadata.put("application_id", applicationId.value());
              metadata.put("external_reference", request.getExternalReference().value());
              metadata.put("payer_reference", request.getPayerReference().value());
              if (request.getSourceSystem() != null) {
                metadata.put("source_system", request.getSourceSystem().value());
              }

              String redirectUrl =
                  (command.redirectUrl() != null && !command.redirectUrl().isBlank())
                      ? command.redirectUrl()
                      : request.getReturnUrl();
              ProviderConnectionConfig connectionConfig =
                  new ProviderConnectionConfig(
                      provider.getCode(),
                      provider.getEnvironment(),
                      provider.getBaseUrl(),
                      provider.getConfigurationReference(),
                      provider.isSupportsRefund(),
                      provider.isSupportsStatusCheck(),
                      provider.isSupportsSubaccountSplit());
              ProviderInitCommand initCommand =
                  new ProviderInitCommand(
                      transaction.getInternalReference(),
                      request.getAmount(),
                      paymentMethod,
                      redirectUrl,
                      command.payerEmail(),
                      command.payerPhoneNumber(),
                      command.payerName(),
                      command.countryCode(),
                      request.getSubaccountId() == null ? null : request.getSubaccountId().value(),
                      metadata);
              return PhaseOneOutcome.proceed(
                  transaction.getId(), request.getId(), connectionConfig, initCommand);
            });

    if (phaseOne.replayedView() != null) {
      return phaseOne.replayedView();
    }

    // Remote provider call strictly OUTSIDE any database transaction.
    PaymentProviderGateway gateway =
        gatewayRegistry.resolve(phaseOne.connectionConfig().providerCode());
    ProviderInitResult initResult;
    try {
      initResult = gateway.initiatePayment(phaseOne.connectionConfig(), phaseOne.initCommand());
    } catch (RuntimeException ex) {
      initResult =
          new ProviderInitResult(
              NormalizedTransactionStatus.UNCERTAIN,
              null,
              null,
              null,
              new ProviderNormalizedError(
                  ProviderErrorCategory.TIMEOUT,
                  "PROVIDER_INIT_UNCERTAIN",
                  "provider call interrupted; verification required",
                  true));
    }

    // Phase 2 (short TX): record normalized provider response (NEVER confirm SUCCEEDED on init).
    ProviderInitResult finalInitResult = initResult;
    return transactionRunner.executeInTransaction(
        () -> {
          Instant now = clock.instant();
          PaymentTransaction tx =
              transactionRepository.loadForApplication(phaseOne.transactionId(), applicationId);
          PaymentRequest request =
              requestRepository.loadForApplication(phaseOne.requestId(), applicationId);
          String providerCode = phaseOne.connectionConfig().providerCode().value();

          if (finalInitResult.status() == NormalizedTransactionStatus.FAILED) {
            String errCode =
                finalInitResult.error() == null
                    ? "PROVIDER_FAILED"
                    : finalInitResult.error().normalizedCode();
            String errMsg =
                finalInitResult.error() == null
                    ? "provider rejected payment initialization"
                    : finalInitResult.error().safeMessage();
            PaymentFailedEvent failedEvent =
                tx.markFailed(
                    finalInitResult.providerTransactionId(),
                    finalInitResult.providerReference(),
                    errCode,
                    errMsg,
                    request.getExternalReference().value(),
                    request.getPayerReference().value(),
                    request.getSourceSystem() == null ? null : request.getSourceSystem().value(),
                    now);
            PaymentRequestStatus prevReqStatus = request.getStatus();
            if (prevReqStatus == PaymentRequestStatus.PROCESSING) {
              request.reopenAfterFailedAttempt(now);
              requestRepository.update(request);
              statusHistoryRepository.append(
                  new PaymentStatusChange(
                      UUID.randomUUID(),
                      applicationId,
                      PaymentEntityType.PAYMENT_REQUEST,
                      request.getId().value().toString(),
                      prevReqStatus.name(),
                      request.getStatus().name(),
                      "TRANSACTION_FAILED",
                      null,
                      errCode,
                      providerCode,
                      now));
            }
            transactionRepository.update(tx);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    TransactionStatus.INITIATED.name(),
                    TransactionStatus.FAILED.name(),
                    "PROVIDER_INIT",
                    finalInitResult.providerReference(),
                    errMsg,
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    "TRANSACTION_FAILED",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    TransactionStatus.INITIATED.name(),
                    TransactionStatus.FAILED.name(),
                    errMsg,
                    finalInitResult.providerReference(),
                    null,
                    "code=" + errCode,
                    now));
            domainEventPublisher.publishPaymentFailed(failedEvent);
          } else {
            boolean uncertain = finalInitResult.status() == NormalizedTransactionStatus.UNCERTAIN;
            String noteCode =
                finalInitResult.error() == null ? null : finalInitResult.error().normalizedCode();
            String noteReason =
                finalInitResult.error() == null ? null : finalInitResult.error().safeMessage();
            tx.markPending(
                finalInitResult.providerTransactionId(),
                finalInitResult.providerReference(),
                finalInitResult.redirectUrl(),
                uncertain,
                noteCode,
                noteReason,
                now);
            transactionRepository.update(tx);
            statusHistoryRepository.append(
                new PaymentStatusChange(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    TransactionStatus.INITIATED.name(),
                    TransactionStatus.PENDING.name(),
                    "PROVIDER_INIT",
                    finalInitResult.providerReference(),
                    uncertain ? noteReason : "awaiting provider confirmation",
                    providerCode,
                    now));
            auditLogger.log(
                new PaymentAuditEntry(
                    UUID.randomUUID(),
                    applicationId,
                    PaymentEntityType.PAYMENT_TRANSACTION,
                    tx.getId().value().toString(),
                    uncertain ? "TRANSACTION_UNCERTAIN" : "TRANSACTION_PENDING",
                    providerCode,
                    ActorType.PAYMENT_PROVIDER,
                    TransactionStatus.INITIATED.name(),
                    TransactionStatus.PENDING.name(),
                    uncertain ? noteReason : null,
                    finalInitResult.providerReference(),
                    null,
                    null,
                    now));
          }

          PaymentTransactionView view = PaymentTransactionMapping.toView(tx);
          idempotencyStore.markCompleted(
              applicationId,
              OPERATION,
              idempotencyKey,
              view.id().toString(),
              viewSerializer.apply(view),
              now);
          return view;
        });
  }

  private PaymentProvider selectOperationalProvider(
      PaymentRequest request, PaymentMethod method, @Nullable ProviderCode requestedProvider) {
    return providerRepository.findActiveByEnvironment(activeEnvironment).stream()
        .filter(p -> requestedProvider == null || p.getCode().equals(requestedProvider))
        .filter(p -> p.getSupportedMethods().contains(method))
        .filter(p -> p.getSupportedCurrencies().contains(request.getAmount().currency()))
        .filter(
            p ->
                (p.getMinAmount() == null
                        || request.getAmount().amount().compareTo(p.getMinAmount()) >= 0)
                    && (p.getMaxAmount() == null
                        || request.getAmount().amount().compareTo(p.getMaxAmount()) <= 0))
        .filter(p -> gatewayRegistry.isOperational(p.getCode()))
        .filter(
            p ->
                secretResolver.hasRequiredSecrets(
                    p.getConfigurationReference(), p.getEnvironment(), p.getAuthMechanism()))
        .min(Comparator.comparing(p -> p.getCode().value()))
        .orElseThrow(
            () ->
                new PaymentProviderUnavailableException(
                    "no active operational provider supports "
                        + method
                        + " for "
                        + request.getAmount().currency().value()));
  }

  private Duration expirationFor(PaymentMethod method) {
    return switch (method) {
      case ORANGE_MONEY, MTN_MOMO -> mobileMoneyExpiration;
      case CARD -> cardExpiration;
      default -> defaultExpiration;
    };
  }

  private static String hashCommand(Command command) {
    return RequestPayloadHasher.sha256Of(
        command.requestId().toString(),
        command.paymentMethod(),
        command.providerCode(),
        command.payerEmail(),
        command.payerPhoneNumber(),
        command.payerName(),
        command.countryCode(),
        command.redirectUrl());
  }

  private record PhaseOneOutcome(
      @Nullable PaymentTransactionView replayedView,
      @Nullable PaymentTransactionId transactionId,
      @Nullable PaymentRequestId requestId,
      @Nullable ProviderConnectionConfig connectionConfig,
      @Nullable ProviderInitCommand initCommand) {

    static PhaseOneOutcome replay(PaymentTransactionView view) {
      return new PhaseOneOutcome(view, null, null, null, null);
    }

    static PhaseOneOutcome proceed(
        PaymentTransactionId txId,
        PaymentRequestId reqId,
        ProviderConnectionConfig config,
        ProviderInitCommand command) {
      return new PhaseOneOutcome(null, txId, reqId, config, command);
    }
  }

  public record Command(
      String idempotencyKey,
      UUID requestId,
      String paymentMethod,
      @Nullable String providerCode,
      @Nullable String payerEmail,
      @Nullable String payerPhoneNumber,
      @Nullable String payerName,
      @Nullable String countryCode,
      @Nullable String redirectUrl) {}
}
