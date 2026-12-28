package cm.josias.payment.adapter.persistence.jpa.outbound;

import com.domeni.kapita.domain.core.SoftDeleteJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "t_payment_provider")
public class PaymentProviderJpa extends SoftDeleteJpaEntity<UUID> {

  @Id
  @Column(name = "c_id", nullable = false)
  private UUID id;

  @Column(name = "c_code", nullable = false, length = 50)
  private String code;

  @Column(name = "c_name", nullable = false, length = 150)
  private String name;

  @Column(name = "c_provider_type", nullable = false, length = 40)
  private String providerType;

  @Column(name = "c_environment", nullable = false, length = 20)
  private String environment;

  @Column(name = "c_active", nullable = false)
  private boolean active;

  @Column(name = "c_base_url", nullable = false, length = 500)
  private String baseUrl;

  @Column(name = "c_configuration_reference", nullable = false, length = 255)
  private String configurationReference;

  @Column(name = "c_auth_mechanism", nullable = false, length = 40)
  private String authMechanism;

  @Column(name = "c_supported_methods", nullable = false, length = 500)
  private String supportedMethods;

  @Column(name = "c_supported_currencies", nullable = false, length = 255)
  private String supportedCurrencies;

  @Column(name = "c_supports_refund", nullable = false)
  private boolean supportsRefund;

  @Column(name = "c_supports_status_check", nullable = false)
  private boolean supportsStatusCheck;

  @Column(name = "c_supports_subaccount_split", nullable = false)
  private boolean supportsSubaccountSplit;

  @Column(name = "c_min_amount", precision = 19, scale = 4)
  private BigDecimal minAmount;

  @Column(name = "c_max_amount", precision = 19, scale = 4)
  private BigDecimal maxAmount;

  @Column(name = "c_created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "c_updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PaymentProviderJpa other = (PaymentProviderJpa) o;
    return Objects.equals(id, other.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
