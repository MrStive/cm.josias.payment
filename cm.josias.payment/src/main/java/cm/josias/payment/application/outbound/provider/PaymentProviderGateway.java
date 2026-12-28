package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.provider.UnsupportedProviderConnectorException;
import java.util.List;

/**
 * Common port implemented by each independent payment provider connector (P03 §5.5). Adding a new
 * provider requires adding a connector adapter without modifying the core domain.
 */
public interface PaymentProviderGateway {

  String supportedProviderCode();

  ProviderInitResult initiatePayment(ProviderConnectionConfig config, ProviderInitCommand command);

  ProviderStatusResult checkTransactionStatus(
      ProviderConnectionConfig config, ProviderStatusQuery query);

  ProviderRefundResult initiateRefund(
      ProviderConnectionConfig config, ProviderRefundCommand command);

  VerifiedProviderNotification verifyAndParseNotification(
      ProviderConnectionConfig config, RawProviderNotification notification);

  default ProviderSubaccountResult createSubaccount(
      ProviderConnectionConfig config, ProviderSubaccountCommand command) {
    throw new UnsupportedProviderConnectorException(
        "provider " + supportedProviderCode() + " does not support subaccount split creation");
  }

  default List<ProviderStatusResult> listTransactions(
      ProviderConnectionConfig config, ProviderStatementQuery query) {
    throw new UnsupportedProviderConnectorException(
        "provider " + supportedProviderCode() + " does not support statement listing API");
  }
}
