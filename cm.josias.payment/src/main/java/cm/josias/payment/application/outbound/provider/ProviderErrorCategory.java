package cm.josias.payment.application.outbound.provider;

public enum ProviderErrorCategory {
  AUTHENTICATION_ERROR,
  INVALID_REQUEST,
  REJECTED_BY_PROVIDER,
  NOT_FOUND,
  TIMEOUT,
  PROVIDER_UNAVAILABLE,
  CIRCUIT_OPEN,
  CONFIGURATION_ERROR
}
