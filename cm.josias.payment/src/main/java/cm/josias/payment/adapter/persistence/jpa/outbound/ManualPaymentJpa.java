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
@Table(name = "t_manual_payment")
public class ManualPaymentJpa extends SoftDeleteJpaEntity<UUID> {

  @Id
  @Column(name = "c_id", nullable = false)
  private UUID id;

  @Column(name = "c_application_id", nullable = false, length = 100)
  private String applicationId;

  @Column(name = "c_amount", nullable = false, precision = 19, scale = 4)
  private BigDecimal amount;

  @Column(name = "c_currency", nullable = false, length = 3)
  private String currency;

  @Column(name = "c_payment_method", nullable = false, length = 40)
  private String paymentMethod;

  @Column(name = "c_payer_reference", nullable = false, length = 255)
  private String payerReference;

  @Column(name = "c_external_reference", nullable = false, length = 255)
  private String externalReference;

  @Column(name = "c_source_system", length = 100)
  private String sourceSystem;

  @Column(name = "c_external_transfer_reference", length = 255)
  private String externalTransferReference;

  @Column(name = "c_recorded_by", nullable = false, length = 255)
  private String recordedBy;

  @Column(name = "c_received_at", nullable = false)
  private Instant receivedAt;

  @Column(name = "c_recorded_at", nullable = false)
  private Instant recordedAt;

  @Column(name = "c_description", length = 1000)
  private String description;

  @Column(name = "c_status", nullable = false, length = 30)
  private String status;

  @Column(name = "c_potential_duplicate", nullable = false)
  private boolean potentialDuplicate;

  @Column(name = "c_duplicate_warning", length = 1000)
  private String duplicateWarning;

  @Column(name = "c_validated_by", length = 255)
  private String validatedBy;

  @Column(name = "c_validated_at")
  private Instant validatedAt;

  @Column(name = "c_rejected_by", length = 255)
  private String rejectedBy;

  @Column(name = "c_rejected_at")
  private Instant rejectedAt;

  @Column(name = "c_rejection_reason", length = 1000)
  private String rejectionReason;

  @Column(name = "c_cancelled_by", length = 255)
  private String cancelledBy;

  @Column(name = "c_cancelled_at")
  private Instant cancelledAt;

  @Column(name = "c_cancellation_reason", length = 1000)
  private String cancellationReason;

  @Column(name = "c_updated_at", nullable = false)
  private Instant updatedAt;

  @Override
  public boolean equals(Object o) {
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    ManualPaymentJpa other = (ManualPaymentJpa) o;
    return Objects.equals(id, other.id);
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(id);
  }
}
