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
@Table(name = "t_payment_request")
public class PaymentRequestJpa extends SoftDeleteJpaEntity<UUID> {

  @Id
  @Column(name = "c_id", nullable = false)
  private UUID id;

  @Column(name = "c_application_id", nullable = false, length = 100)
  private String applicationId;

  @Column(name = "c_amount", nullable = false, precision = 19, scale = 4)
  private BigDecimal amount;

  @Column(name = "c_currency", nullable = false, length = 3)
  private String currency;

  @Column(name = "c_payer_reference", nullable = false, length = 255)
  private String payerReference;

  @Column(name = "c_external_reference", nullable = false, length = 255)
  private String externalReference;

  @Column(name = "c_source_system", length = 100)
  private String sourceSystem;

  @Column(name = "c_description", length = 1000)
  private String description;

  @Column(name = "c_preferred_method", length = 40)
  private String preferredMethod;

  @Column(name = "c_return_url", length = 500)
  private String returnUrl;

  @Column(name = "c_fee_bearer", nullable = false, length = 20)
  private String feeBearer;

  @Column(name = "c_subaccount_id", length = 100)
  private String subaccountId;

  @Column(name = "c_status", nullable = false, length = 30)
  private String status;

  @Column(name = "c_expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "c_cancelled_at")
  private Instant cancelledAt;

  @Column(name = "c_expired_at")
  private Instant expiredAt;

  @Column(name = "c_cancellation_reason", length = 1000)
  private String cancellationReason;

  @Column(name = "c_created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "c_updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PaymentRequestJpa other = (PaymentRequestJpa) o;
    return Objects.equals(id, other.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
