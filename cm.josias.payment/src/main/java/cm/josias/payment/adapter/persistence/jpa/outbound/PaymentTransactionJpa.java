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
@Table(name = "t_payment_transaction")
public class PaymentTransactionJpa extends SoftDeleteJpaEntity<UUID> {

  @Id
  @Column(name = "c_id", nullable = false)
  private UUID id;

  @Column(name = "c_payment_request_id", nullable = false)
  private UUID paymentRequestId;

  @Column(name = "c_application_id", nullable = false, length = 100)
  private String applicationId;

  @Column(name = "c_internal_reference", nullable = false, length = 100)
  private String internalReference;

  @Column(name = "c_provider_code", nullable = false, length = 50)
  private String providerCode;

  @Column(name = "c_provider_environment", nullable = false, length = 20)
  private String providerEnvironment;

  @Column(name = "c_provider_transaction_id", length = 150)
  private String providerTransactionId;

  @Column(name = "c_provider_reference", length = 150)
  private String providerReference;

  @Column(name = "c_payment_method", nullable = false, length = 40)
  private String paymentMethod;

  @Column(name = "c_amount", nullable = false, precision = 19, scale = 4)
  private BigDecimal amount;

  @Column(name = "c_currency", nullable = false, length = 3)
  private String currency;

  @Column(name = "c_provider_fee_amount", precision = 19, scale = 4)
  private BigDecimal providerFeeAmount;

  @Column(name = "c_redirect_url", length = 1000)
  private String redirectUrl;

  @Column(name = "c_status", nullable = false, length = 30)
  private String status;

  @Column(name = "c_uncertain", nullable = false)
  private boolean uncertain;

  @Column(name = "c_failure_code", length = 100)
  private String failureCode;

  @Column(name = "c_failure_reason", length = 1000)
  private String failureReason;

  @Column(name = "c_initiated_at", nullable = false)
  private Instant initiatedAt;

  @Column(name = "c_confirmed_at")
  private Instant confirmedAt;

  @Column(name = "c_expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "c_updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    PaymentTransactionJpa other = (PaymentTransactionJpa) o;
    return Objects.equals(id, other.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
