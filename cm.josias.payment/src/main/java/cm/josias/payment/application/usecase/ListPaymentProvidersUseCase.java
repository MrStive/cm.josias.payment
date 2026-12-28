package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.PaymentProviderRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public class ListPaymentProvidersUseCase {

  private final PaymentProviderRepository providerRepository;

  public ListPaymentProvidersUseCase(PaymentProviderRepository providerRepository) {
    this.providerRepository = Objects.requireNonNull(providerRepository, "providerRepository");
  }

  public List<PaymentProviderView> execute(Query query) {
    Objects.requireNonNull(query, "query must not be null");
    ProviderEnvironment environment =
        query.environment() == null || query.environment().isBlank()
            ? null
            : PaymentProviderMapping.parseEnvironment(query.environment());
    return providerRepository.findAll(environment, query.active(), query.page());
  }

  public record Query(@Nullable String environment, @Nullable Boolean active, PageSpec page) {}
}
