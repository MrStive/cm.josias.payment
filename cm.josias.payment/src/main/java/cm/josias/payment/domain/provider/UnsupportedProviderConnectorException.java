package cm.josias.payment.domain.provider;

import static cm.josias.payment.domain.ErrorCodes.PAYMENT_422_002;

import cm.josias.payment.domain.DomainException;

public class UnsupportedProviderConnectorException extends DomainException {

  public UnsupportedProviderConnectorException(String message) {
    super(PAYMENT_422_002, message);
  }
}
