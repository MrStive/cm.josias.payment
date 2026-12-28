package cm.josias.payment.domain.provider;

import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.common.PaymentMethod;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Rich aggregate representing a payment provider integration configuration (P03). Never stores
 * cleartext provider secrets — only validated external references (e.g. {@code env:FLUTTERWAVE}).
 */
public class PaymentProvider {

  private static final int MAX_NAME_LENGTH = 150;
  private static final int MAX_BASE_URL_LENGTH = 500;
  private static final int MAX_CONFIG_REF_LENGTH = 255;
  private static final int MAX_AMOUNT_SCALE = 4;
  private static final List<String> ALLOWED_REF_PREFIXES = List.of("env:", "secret:", "vault:");
  private static final List<String> FORBIDDEN_SECRET_PREFIXES =
      List.of("flwseck", "flwpubk", "sk_live_", "sk_test_", "bearer ", "whsec_");

  private final PaymentProviderId id;
  private final ProviderCode code;
  private final ProviderType providerType;
  private final ProviderEnvironment environment;
  private final Instant createdAt;

  private String name;
  private boolean active;
  private String baseUrl;
  private String configurationReference;
  private ProviderAuthMechanism authMechanism;
  private Set<PaymentMethod> supportedMethods;
  private Set<CurrencyCode> supportedCurrencies;
  private boolean supportsRefund;
  private boolean supportsStatusCheck;
  private boolean supportsSubaccountSplit;
  @Nullable private BigDecimal minAmount;
  @Nullable private BigDecimal maxAmount;
  private Instant updatedAt;

  private PaymentProvider(
      PaymentProviderId id,
      ProviderCode code,
      String name,
      ProviderType providerType,
      ProviderEnvironment environment,
      boolean active,
      String baseUrl,
      String configurationReference,
      ProviderAuthMechanism authMechanism,
      Set<PaymentMethod> supportedMethods,
      Set<CurrencyCode> supportedCurrencies,
      boolean supportsRefund,
      boolean supportsStatusCheck,
      boolean supportsSubaccountSplit,
      @Nullable BigDecimal minAmount,
      @Nullable BigDecimal maxAmount,
      Instant createdAt,
      Instant updatedAt) {
    this.id = Objects.requireNonNull(id, "id must not be null");
    this.code = Objects.requireNonNull(code, "code must not be null");
    this.providerType = Objects.requireNonNull(providerType, "providerType must not be null");
    this.environment = Objects.requireNonNull(environment, "environment must not be null");
    this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    this.active = active;
    applyMutableConfiguration(
        name,
        baseUrl,
        configurationReference,
        authMechanism,
        supportedMethods,
        supportedCurrencies,
        supportsRefund,
        supportsStatusCheck,
        supportsSubaccountSplit,
        minAmount,
        maxAmount,
        updatedAt);
  }

  public static PaymentProvider create(
      PaymentProviderId id,
      ProviderCode code,
      String name,
      ProviderType providerType,
      ProviderEnvironment environment,
      boolean active,
      String baseUrl,
      String configurationReference,
      ProviderAuthMechanism authMechanism,
      Set<PaymentMethod> supportedMethods,
      Set<CurrencyCode> supportedCurrencies,
      boolean supportsRefund,
      boolean supportsStatusCheck,
      boolean supportsSubaccountSplit,
      @Nullable BigDecimal minAmount,
      @Nullable BigDecimal maxAmount,
      Instant now) {
    return new PaymentProvider(
        id,
        code,
        name,
        providerType,
        environment,
        active,
        baseUrl,
        configurationReference,
        authMechanism,
        supportedMethods,
        supportedCurrencies,
        supportsRefund,
        supportsStatusCheck,
        supportsSubaccountSplit,
        minAmount,
        maxAmount,
        now,
        now);
  }

  public static PaymentProvider reconstitute(
      PaymentProviderId id,
      ProviderCode code,
      String name,
      ProviderType providerType,
      ProviderEnvironment environment,
      boolean active,
      String baseUrl,
      String configurationReference,
      ProviderAuthMechanism authMechanism,
      Set<PaymentMethod> supportedMethods,
      Set<CurrencyCode> supportedCurrencies,
      boolean supportsRefund,
      boolean supportsStatusCheck,
      boolean supportsSubaccountSplit,
      @Nullable BigDecimal minAmount,
      @Nullable BigDecimal maxAmount,
      Instant createdAt,
      Instant updatedAt) {
    return new PaymentProvider(
        id,
        code,
        name,
        providerType,
        environment,
        active,
        baseUrl,
        configurationReference,
        authMechanism,
        supportedMethods,
        supportedCurrencies,
        supportsRefund,
        supportsStatusCheck,
        supportsSubaccountSplit,
        minAmount,
        maxAmount,
        createdAt,
        updatedAt);
  }

  public void updateConfiguration(
      String name,
      String baseUrl,
      String configurationReference,
      ProviderAuthMechanism authMechanism,
      Set<PaymentMethod> supportedMethods,
      Set<CurrencyCode> supportedCurrencies,
      boolean supportsRefund,
      boolean supportsStatusCheck,
      boolean supportsSubaccountSplit,
      @Nullable BigDecimal minAmount,
      @Nullable BigDecimal maxAmount,
      Instant updatedAt) {
    applyMutableConfiguration(
        name,
        baseUrl,
        configurationReference,
        authMechanism,
        supportedMethods,
        supportedCurrencies,
        supportsRefund,
        supportsStatusCheck,
        supportsSubaccountSplit,
        minAmount,
        maxAmount,
        updatedAt);
  }

  public void changeActivation(boolean active, Instant updatedAt) {
    this.active = active;
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
  }

  public boolean supports(PaymentMethod method, CurrencyCode currency) {
    return active && supportedMethods.contains(method) && supportedCurrencies.contains(currency);
  }

  public boolean isAmountWithinBounds(Money money) {
    Objects.requireNonNull(money, "money must not be null");
    if (minAmount != null && money.amount().compareTo(minAmount) < 0) {
      return false;
    }
    if (maxAmount != null && money.amount().compareTo(maxAmount) > 0) {
      return false;
    }
    return true;
  }

  private void applyMutableConfiguration(
      String name,
      String baseUrl,
      String configurationReference,
      ProviderAuthMechanism authMechanism,
      Set<PaymentMethod> supportedMethods,
      Set<CurrencyCode> supportedCurrencies,
      boolean supportsRefund,
      boolean supportsStatusCheck,
      boolean supportsSubaccountSplit,
      @Nullable BigDecimal minAmount,
      @Nullable BigDecimal maxAmount,
      Instant updatedAt) {
    this.name = validateName(name);
    this.baseUrl = validateBaseUrl(baseUrl);
    this.configurationReference = validateConfigurationReference(configurationReference);
    this.authMechanism = Objects.requireNonNull(authMechanism, "authMechanism must not be null");
    if (supportedMethods == null || supportedMethods.isEmpty()) {
      throw new InvalidDomainValueException("supportedMethods must not be empty");
    }
    if (supportedCurrencies == null || supportedCurrencies.isEmpty()) {
      throw new InvalidDomainValueException("supportedCurrencies must not be empty");
    }
    validateBounds(minAmount, maxAmount);
    this.supportedMethods = Set.copyOf(supportedMethods);
    this.supportedCurrencies = Set.copyOf(supportedCurrencies);
    this.supportsRefund = supportsRefund;
    this.supportsStatusCheck = supportsStatusCheck;
    this.supportsSubaccountSplit = supportsSubaccountSplit;
    this.minAmount = minAmount;
    this.maxAmount = maxAmount;
    this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
  }

  private static String validateName(String name) {
    if (name == null || name.isBlank()) {
      throw new InvalidDomainValueException("provider name must not be blank");
    }
    String trimmed = name.trim();
    if (trimmed.length() > MAX_NAME_LENGTH) {
      throw new InvalidDomainValueException(
          "provider name must not exceed " + MAX_NAME_LENGTH + " characters");
    }
    return trimmed;
  }

  private static String validateBaseUrl(String baseUrl) {
    if (baseUrl == null || baseUrl.isBlank()) {
      throw new InvalidDomainValueException("baseUrl must not be blank");
    }
    String trimmed = baseUrl.trim();
    if (trimmed.length() > MAX_BASE_URL_LENGTH) {
      throw new InvalidDomainValueException(
          "baseUrl must not exceed " + MAX_BASE_URL_LENGTH + " characters");
    }
    URI uri;
    try {
      uri = URI.create(trimmed);
    } catch (IllegalArgumentException exception) {
      throw new InvalidDomainValueException("baseUrl is not a valid URI");
    }
    String scheme = uri.getScheme();
    if (scheme == null
        || (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme))
        || uri.getHost() == null
        || uri.getHost().isBlank()) {
      throw new InvalidDomainValueException("baseUrl must be an absolute http or https URL");
    }
    if (uri.getRawUserInfo() != null) {
      throw new InvalidDomainValueException("baseUrl must not contain embedded credentials");
    }
    return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
  }

  private static String validateConfigurationReference(String configurationReference) {
    if (configurationReference == null || configurationReference.isBlank()) {
      throw new InvalidDomainValueException("configurationReference must not be blank");
    }
    String trimmed = configurationReference.trim();
    if (trimmed.length() > MAX_CONFIG_REF_LENGTH) {
      throw new InvalidDomainValueException(
          "configurationReference must not exceed " + MAX_CONFIG_REF_LENGTH + " characters");
    }
    String lower = trimmed.toLowerCase(Locale.ROOT);
    for (String forbidden : FORBIDDEN_SECRET_PREFIXES) {
      if (lower.startsWith(forbidden)) {
        throw new InvalidDomainValueException(
            "configurationReference must not contain a raw secret value");
      }
    }
    boolean hasAllowedPrefix = ALLOWED_REF_PREFIXES.stream().anyMatch(lower::startsWith);
    if (!hasAllowedPrefix) {
      throw new InvalidDomainValueException(
          "configurationReference must use a reference prefix (env:, secret:, or vault:)");
    }
    String keyPart = trimmed.substring(trimmed.indexOf(':') + 1);
    if (keyPart.isBlank()) {
      throw new InvalidDomainValueException("configurationReference target name must not be blank");
    }
    return trimmed;
  }

  private static void validateBounds(
      @Nullable BigDecimal minAmount, @Nullable BigDecimal maxAmount) {
    if (minAmount != null) {
      if (minAmount.compareTo(BigDecimal.ZERO) < 0) {
        throw new InvalidDomainValueException("minAmount must not be negative");
      }
      if (minAmount.stripTrailingZeros().scale() > MAX_AMOUNT_SCALE) {
        throw new InvalidDomainValueException(
            "minAmount scale must not exceed " + MAX_AMOUNT_SCALE);
      }
    }
    if (maxAmount != null) {
      if (maxAmount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new InvalidDomainValueException("maxAmount must be strictly positive");
      }
      if (maxAmount.stripTrailingZeros().scale() > MAX_AMOUNT_SCALE) {
        throw new InvalidDomainValueException(
            "maxAmount scale must not exceed " + MAX_AMOUNT_SCALE);
      }
    }
    if (minAmount != null && maxAmount != null && maxAmount.compareTo(minAmount) < 0) {
      throw new InvalidDomainValueException("maxAmount must be greater than or equal to minAmount");
    }
  }

  public PaymentProviderId getId() {
    return id;
  }

  public ProviderCode getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public ProviderType getProviderType() {
    return providerType;
  }

  public ProviderEnvironment getEnvironment() {
    return environment;
  }

  public boolean isActive() {
    return active;
  }

  public String getBaseUrl() {
    return baseUrl;
  }

  public String getConfigurationReference() {
    return configurationReference;
  }

  public ProviderAuthMechanism getAuthMechanism() {
    return authMechanism;
  }

  public Set<PaymentMethod> getSupportedMethods() {
    return supportedMethods;
  }

  public Set<CurrencyCode> getSupportedCurrencies() {
    return supportedCurrencies;
  }

  public boolean isSupportsRefund() {
    return supportsRefund;
  }

  public boolean isSupportsStatusCheck() {
    return supportsStatusCheck;
  }

  public boolean isSupportsSubaccountSplit() {
    return supportsSubaccountSplit;
  }

  @Nullable
  public BigDecimal getMinAmount() {
    return minAmount;
  }

  @Nullable
  public BigDecimal getMaxAmount() {
    return maxAmount;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
