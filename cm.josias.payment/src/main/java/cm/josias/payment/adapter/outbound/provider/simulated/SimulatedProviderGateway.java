package cm.josias.payment.adapter.outbound.provider.simulated;

import cm.josias.payment.application.outbound.provider.NormalizedTransactionStatus;
import cm.josias.payment.application.outbound.provider.PaymentProviderGateway;
import cm.josias.payment.application.outbound.provider.ProviderConnectionConfig;
import cm.josias.payment.application.outbound.provider.ProviderInitCommand;
import cm.josias.payment.application.outbound.provider.ProviderInitResult;
import cm.josias.payment.application.outbound.provider.ProviderRefundCommand;
import cm.josias.payment.application.outbound.provider.ProviderRefundResult;
import cm.josias.payment.application.outbound.provider.ProviderStatusQuery;
import cm.josias.payment.application.outbound.provider.ProviderStatusResult;
import cm.josias.payment.application.outbound.provider.RawProviderNotification;
import cm.josias.payment.application.outbound.provider.VerifiedProviderNotification;
import java.time.Instant;
import java.util.UUID;

/**
 * Deterministic simulator connector used in automated tests and local sandbox verification without
 * external network calls.
 */
public class SimulatedProviderGateway implements PaymentProviderGateway {

  public static final String PROVIDER_CODE = "SIMULATED";

  @Override
  public String supportedProviderCode() {
    return PROVIDER_CODE;
  }

  @Override
  public ProviderInitResult initiatePayment(
      ProviderConnectionConfig config, ProviderInitCommand command) {
    return new ProviderInitResult(
        NormalizedTransactionStatus.PENDING,
        "SIM-" + UUID.randomUUID(),
        "SIM-REF-" + command.internalReference(),
        command.redirectUrl(),
        null);
  }

  @Override
  public ProviderStatusResult checkTransactionStatus(
      ProviderConnectionConfig config, ProviderStatusQuery query) {
    return new ProviderStatusResult(
        NormalizedTransactionStatus.PENDING,
        query.providerTransactionId(),
        "SIM-REF-" + query.internalReference(),
        query.internalReference(),
        null,
        null,
        null,
        "SIMULATED_PENDING",
        Instant.now(),
        null);
  }

  @Override
  public ProviderRefundResult initiateRefund(
      ProviderConnectionConfig config, ProviderRefundCommand command) {
    return new ProviderRefundResult(
        NormalizedTransactionStatus.PENDING, "SIM-RFD-" + command.internalRefundReference(), null);
  }

  @Override
  public VerifiedProviderNotification verifyAndParseNotification(
      ProviderConnectionConfig config, RawProviderNotification notification) {
    String signature = notification.headersLowercase().get("x-simulated-signature");
    if (!"valid".equals(signature)) {
      return VerifiedProviderNotification.unauthenticated("invalid simulated signature");
    }
    return new VerifiedProviderNotification(
        true,
        "charge.completed",
        null,
        null,
        null,
        null,
        NormalizedTransactionStatus.PENDING,
        null,
        null);
  }
}
