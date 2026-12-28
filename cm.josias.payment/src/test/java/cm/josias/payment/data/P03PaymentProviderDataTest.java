package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class P03PaymentProviderDataTest extends AbstractPostgresDataTest {

  @Autowired private PaymentProviderRepository providerRepository;

  @Test
  void shouldPersistUpdateVersionAndFilterProviders() {
    UUID id = UUID.fromString("30000000-0000-4000-8000-000000000001");
    Instant now = Instant.parse("2026-12-28T10:00:00Z");
    PaymentProvider provider =
        PaymentProvider.create(
            PaymentProviderId.of(id),
            ProviderCode.of("FLUTTERWAVE"),
            "Flutterwave Sandbox",
            ProviderType.AGGREGATOR,
            ProviderEnvironment.SANDBOX,
            true,
            "https://api.flutterwave.com",
            "env:FLUTTERWAVE",
            ProviderAuthMechanism.BEARER_SECRET_KEY,
            Set.of(PaymentMethod.CARD, PaymentMethod.ORANGE_MONEY),
            Set.of(CurrencyCode.of("XAF")),
            true,
            true,
            true,
            new BigDecimal("100"),
            new BigDecimal("2800000"),
            now);

    providerRepository.insert(provider);

    PaymentProvider loaded = providerRepository.load(PaymentProviderId.of(id));
    loaded.changeActivation(false, now.plusSeconds(30));
    PaymentProvider updated = providerRepository.update(loaded);
    assertThat(updated.isActive()).isFalse();

    Long version =
        jdbcTemplate.queryForObject(
            "SELECT c_version FROM t_payment_provider WHERE c_id = ?", Long.class, id);
    assertThat(version).isGreaterThan(0L);

    List<PaymentProviderView> inactive =
        providerRepository.findAll(ProviderEnvironment.SANDBOX, false, new PageSpec(0, 10));
    assertThat(inactive).hasSize(1);
    assertThat(inactive.getFirst().code()).isEqualTo("FLUTTERWAVE");
  }

  @Test
  void shouldEnforceUniqueCodeEnvironmentForActiveRowsAndAllowReuseAfterSoftDelete() {
    UUID id1 = UUID.fromString("30000000-0000-4000-8000-000000000010");
    UUID id2 = UUID.fromString("30000000-0000-4000-8000-000000000011");
    Instant now = Instant.parse("2026-12-28T10:00:00Z");

    providerRepository.insert(
        PaymentProvider.create(
            PaymentProviderId.of(id1),
            ProviderCode.of("SIMULATED"),
            "Sim 1",
            ProviderType.SIMULATOR,
            ProviderEnvironment.SANDBOX,
            true,
            "https://sim.example.com",
            "env:SIMULATED",
            ProviderAuthMechanism.BEARER_SECRET_KEY,
            Set.of(PaymentMethod.CARD),
            Set.of(CurrencyCode.of("XAF")),
            true,
            true,
            false,
            null,
            null,
            now));

    // Duplicate active (code, environment) rejected by partial unique index
    assertThatThrownBy(
            () ->
                jdbcTemplate.update(
                    """
                    INSERT INTO t_payment_provider (
                      c_id, c_code, c_name, c_provider_type, c_environment, c_active,
                      c_base_url, c_configuration_reference, c_auth_mechanism,
                      c_supported_methods, c_supported_currencies,
                      c_supports_refund, c_supports_status_check, c_supports_subaccount_split,
                      c_created_at, c_updated_at, c_deleted, c_version
                    )
                    VALUES (?, 'SIMULATED', 'Dup', 'SIMULATOR', 'SANDBOX', true,
                            'https://sim.example.com', 'env:SIMULATED', 'BEARER_SECRET_KEY',
                            'CARD', 'XAF', true, true, false,
                            CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, false, 0)
                    """,
                    id2))
        .isInstanceOf(DataIntegrityViolationException.class);

    // Soft-delete allows re-registering the same (code, environment)
    jdbcTemplate.update("UPDATE t_payment_provider SET c_deleted = true WHERE c_id = ?", id1);
    assertThatThrownBy(() -> providerRepository.load(PaymentProviderId.of(id1)))
        .isInstanceOf(PaymentProviderNotFoundException.class);

    providerRepository.insert(
        PaymentProvider.create(
            PaymentProviderId.of(id2),
            ProviderCode.of("SIMULATED"),
            "Sim 2",
            ProviderType.SIMULATOR,
            ProviderEnvironment.SANDBOX,
            true,
            "https://sim.example.com",
            "env:SIMULATED",
            ProviderAuthMechanism.BEARER_SECRET_KEY,
            Set.of(PaymentMethod.CARD),
            Set.of(CurrencyCode.of("XAF")),
            true,
            true,
            false,
            null,
            null,
            now));
    assertThat(
            providerRepository.existsByCodeAndEnvironment(
                ProviderCode.of("SIMULATED"), ProviderEnvironment.SANDBOX))
        .isTrue();
  }
}
