package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentProviderView;
import cm.josias.payment.domain.provider.PaymentProvider;
import cm.josias.payment.domain.provider.PaymentProviderId;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface PaymentProviderRepository {

  void insert(PaymentProvider provider);

  PaymentProvider update(PaymentProvider provider);

  PaymentProvider load(PaymentProviderId id);

  Optional<PaymentProvider> findByCodeAndEnvironment(
      ProviderCode code, ProviderEnvironment environment);

  boolean existsByCodeAndEnvironment(ProviderCode code, ProviderEnvironment environment);

  List<PaymentProviderView> findAll(
      @Nullable ProviderEnvironment environment, @Nullable Boolean active, PageSpec page);

  List<PaymentProvider> findActiveByEnvironment(ProviderEnvironment environment);
}
