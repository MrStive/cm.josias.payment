package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.PaymentMethod;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.PaymentProviderNotFoundException;
import cm.josias.payment.domain.provider.ProviderAuthMechanism;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.provider.ProviderType;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;

class JpaPaymentProviderRepository implements PaymentProviderRepository {

  private final PaymentProviderSpringRepository springRepository;

  JpaPaymentProviderRepository(PaymentProviderSpringRepository springRepository) {
    this.springRepository = springRepository;
  }

  @Override
  public void insert(PaymentProvider provider) {
    PaymentProviderJpa jpa = new PaymentProviderJpa();
    jpa.setId(provider.getId().value());
    jpa.setCode(provider.getCode().value());
    jpa.setProviderType(provider.getProviderType().name());
    jpa.setEnvironment(provider.getEnvironment().name());
    jpa.setCreatedAt(provider.getCreatedAt());
    applyMutableFields(provider, jpa);
    springRepository.save(jpa);
  }

  @Override
  public PaymentProvider update(PaymentProvider provider) {
    PaymentProviderJpa managed =
        springRepository
            .findById(provider.getId().value())
            .orElseThrow(PaymentProviderNotFoundException::new);
    applyMutableFields(provider, managed);
    return toDomain(springRepository.save(managed));
  }

  @Override
  public PaymentProvider load(PaymentProviderId id) {
    return springRepository
        .findById(id.value())
        .map(JpaPaymentProviderRepository::toDomain)
        .orElseThrow(PaymentProviderNotFoundException::new);
  }

  @Override
  public Optional<PaymentProvider> findByCodeAndEnvironment(
      ProviderCode code, ProviderEnvironment environment) {
    return springRepository
        .findByCodeAndEnvironment(code.value(), environment.name())
        .map(JpaPaymentProviderRepository::toDomain);
  }

  @Override
  public boolean existsByCodeAndEnvironment(ProviderCode code, ProviderEnvironment environment) {
    return springRepository.existsByCodeAndEnvironment(code.value(), environment.name());
  }

  @Override
  public List<PaymentProviderView> findAll(
      @Nullable ProviderEnvironment environment, @Nullable Boolean active, PageSpec page) {
    return springRepository
        .findFiltered(
            environment == null ? null : environment.name(),
            active,
            PageRequest.of(page.page(), page.size()))
        .stream()
        .map(JpaPaymentProviderRepository::toView)
        .toList();
  }

  @Override
  public List<PaymentProvider> findActiveByEnvironment(ProviderEnvironment environment) {
    return springRepository.findActiveByEnvironment(environment.name()).stream()
        .map(JpaPaymentProviderRepository::toDomain)
        .toList();
  }

  void softDelete(PaymentProviderId id) {
    springRepository.deleteById(id.value());
  }

  private static void applyMutableFields(PaymentProvider source, PaymentProviderJpa target) {
    target.setName(source.getName());
    target.setActive(source.isActive());
    target.setBaseUrl(source.getBaseUrl());
    target.setConfigurationReference(source.getConfigurationReference());
    target.setAuthMechanism(source.getAuthMechanism().name());
    target.setSupportedMethods(
        source.getSupportedMethods().stream()
            .map(Enum::name)
            .sorted()
            .collect(Collectors.joining(",")));
    target.setSupportedCurrencies(
        source.getSupportedCurrencies().stream()
            .map(CurrencyCode::value)
            .sorted()
            .collect(Collectors.joining(",")));
    target.setSupportsRefund(source.isSupportsRefund());
    target.setSupportsStatusCheck(source.isSupportsStatusCheck());
    target.setSupportsSubaccountSplit(source.isSupportsSubaccountSplit());
    target.setMinAmount(source.getMinAmount());
    target.setMaxAmount(source.getMaxAmount());
    target.setUpdatedAt(source.getUpdatedAt());
  }

  private static PaymentProvider toDomain(PaymentProviderJpa jpa) {
    Set<PaymentMethod> methods =
        splitCsv(jpa.getSupportedMethods()).stream()
            .map(PaymentMethod::valueOf)
            .collect(Collectors.toUnmodifiableSet());
    Set<CurrencyCode> currencies =
        splitCsv(jpa.getSupportedCurrencies()).stream()
            .map(CurrencyCode::of)
            .collect(Collectors.toUnmodifiableSet());
    return PaymentProvider.reconstitute(
        PaymentProviderId.of(jpa.getId()),
        ProviderCode.of(jpa.getCode()),
        jpa.getName(),
        ProviderType.valueOf(jpa.getProviderType()),
        ProviderEnvironment.valueOf(jpa.getEnvironment()),
        jpa.isActive(),
        jpa.getBaseUrl(),
        jpa.getConfigurationReference(),
        ProviderAuthMechanism.valueOf(jpa.getAuthMechanism()),
        methods,
        currencies,
        jpa.isSupportsRefund(),
        jpa.isSupportsStatusCheck(),
        jpa.isSupportsSubaccountSplit(),
        jpa.getMinAmount(),
        jpa.getMaxAmount(),
        jpa.getCreatedAt(),
        jpa.getUpdatedAt());
  }

  private static PaymentProviderView toView(PaymentProviderJpa jpa) {
    return new PaymentProviderView(
        jpa.getId(),
        jpa.getCode(),
        jpa.getName(),
        jpa.getProviderType(),
        jpa.getEnvironment(),
        jpa.isActive(),
        jpa.getBaseUrl(),
        jpa.getConfigurationReference(),
        jpa.getAuthMechanism(),
        splitCsv(jpa.getSupportedMethods()),
        splitCsv(jpa.getSupportedCurrencies()),
        jpa.isSupportsRefund(),
        jpa.isSupportsStatusCheck(),
        jpa.isSupportsSubaccountSplit(),
        jpa.getMinAmount(),
        jpa.getMaxAmount(),
        jpa.getCreatedAt(),
        jpa.getUpdatedAt());
  }

  private static List<String> splitCsv(String csv) {
    if (csv == null || csv.isBlank()) {
      return List.of();
    }
    return Arrays.stream(csv.split(","))
        .map(String::trim)
        .filter(item -> !item.isEmpty())
        .sorted()
        .toList();
  }
}
