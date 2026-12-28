package cm.josias.payment.application.outbound.provider;

import java.util.Map;

public record RawProviderNotification(Map<String, String> headersLowercase, String rawBody) {

  public RawProviderNotification {
    headersLowercase = headersLowercase == null ? Map.of() : Map.copyOf(headersLowercase);
  }
}
