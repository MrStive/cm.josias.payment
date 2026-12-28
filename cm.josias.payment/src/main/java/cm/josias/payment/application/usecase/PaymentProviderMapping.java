package cm.josias.payment.application.usecase;

import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.provider.ProviderType;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

final class PaymentProviderMapping {

  private PaymentProviderMapping() {}

  static PaymentProviderView toView(PaymentProvider provider) {
    List<String> methods =
        provider.getSupportedMethods().stream().map(Enum::name).sorted().toList();
    List<String> currencies =
        provider.getSupportedCurrencies().stream().map(CurrencyCode::value).sorted().toList();
    return new PaymentProviderView(
        provider.getId().value(),
        provider.getCode().value(),
        provider.getName(),
        provider.getProviderType().name(),
        provider.getEnvironment().name(),
        provider.isActive(),
        provider.getBaseUrl(),
        provider.getConfigurationReference(),
        provider.getAuthMechanism().name(),
        methods,
        currencies,
        provider.isSupportsRefund(),
        provider.isSupportsStatusCheck(),
        provider.isSupportsSubaccountSplit(),
        provider.getMinAmount(),
        provider.getMaxAmount(),
        provider.getCreatedAt(),
        provider.getUpdatedAt());
  }

  static Set<PaymentMethod> parseMethods(Collection<String> rawMethods) {
    if (rawMethods == null || rawMethods.isEmpty()) {
      throw new InvalidDomainValueException("supportedMethods must not be empty");
    }
    return rawMethods.stream()
        .map(PaymentProviderMapping::parseMethod)
        .collect(Collectors.toUnmodifiableSet());
  }

  static PaymentMethod parseMethod(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException("paymentMethod must not be blank");
    }
    try {
      return PaymentMethod.valueOf(raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      throw new InvalidDomainValueException("unknown paymentMethod: " + raw.trim());
    }
  }

  static Set<CurrencyCode> parseCurrencies(Collection<String> rawCurrencies) {
    if (rawCurrencies == null || rawCurrencies.isEmpty()) {
      throw new InvalidDomainValueException("supportedCurrencies must not be empty");
    }
    return rawCurrencies.stream().map(CurrencyCode::of).collect(Collectors.toUnmodifiableSet());
  }

  static ProviderType parseProviderType(String raw) {
    return parseEnum(raw, ProviderType.class, "providerType");
  }

  static ProviderEnvironment parseEnvironment(String raw) {
    return parseEnum(raw, ProviderEnvironment.class, "environment");
  }

  static ProviderAuthMechanism parseAuthMechanism(String raw) {
    return parseEnum(raw, ProviderAuthMechanism.class, "authMechanism");
  }

  private static <E extends Enum<E>> E parseEnum(String raw, Class<E> enumClass, String fieldName) {
    if (raw == null || raw.isBlank()) {
      throw new InvalidDomainValueException(fieldName + " must not be blank");
    }
    try {
      return Enum.valueOf(enumClass, raw.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      throw new InvalidDomainValueException("unknown " + fieldName + ": " + raw.trim());
    }
  }
}
