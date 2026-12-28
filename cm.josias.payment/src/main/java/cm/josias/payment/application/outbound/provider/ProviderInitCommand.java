package cm.josias.payment.application.outbound.provider;

import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record ProviderInitCommand(
    String internalReference,
    Money amount,
    PaymentMethod paymentMethod,
    @Nullable String redirectUrl,
    @Nullable String payerEmail,
    @Nullable String payerPhoneNumber,
    @Nullable String payerName,
    @Nullable String countryCode,
    @Nullable String subaccountId,
    Map<String, String> opaqueMetadata) {

  public ProviderInitCommand {
    opaqueMetadata = opaqueMetadata == null ? Map.of() : Map.copyOf(opaqueMetadata);
  }
}
