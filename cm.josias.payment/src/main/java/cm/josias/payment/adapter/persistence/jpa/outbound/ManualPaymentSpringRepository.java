package cm.josias.payment.adapter.persistence.jpa.outbound;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ManualPaymentSpringRepository extends JpaRepository<ManualPaymentJpa, UUID> {

  Optional<ManualPaymentJpa> findByIdAndApplicationId(UUID id, String applicationId);

  @Query(
      """
      SELECT m FROM ManualPaymentJpa m
      WHERE m.applicationId = :applicationId
        AND (:status IS NULL OR m.status = :status)
        AND (:paymentMethod IS NULL OR m.paymentMethod = :paymentMethod)
        AND (:externalReference IS NULL OR m.externalReference = :externalReference)
        AND (:payerReference IS NULL OR m.payerReference = :payerReference)
      ORDER BY m.recordedAt DESC, m.id ASC
      """)
  List<ManualPaymentJpa> findFilteredForApplication(
      @Param("applicationId") String applicationId,
      @Param("status") @Nullable String status,
      @Param("paymentMethod") @Nullable String paymentMethod,
      @Param("externalReference") @Nullable String externalReference,
      @Param("payerReference") @Nullable String payerReference,
      Pageable pageable);

  @Query(
      """
      SELECT m FROM ManualPaymentJpa m
      WHERE m.applicationId = :applicationId
        AND m.status NOT IN ('REJECTED', 'CANCELLED')
        AND (
          m.externalReference = :externalReference
          OR (
            m.paymentMethod = :paymentMethod
            AND m.currency = :currency
            AND m.amount = :amount
            AND m.payerReference = :payerReference
          )
        )
      ORDER BY m.recordedAt DESC, m.id ASC
      """)
  List<ManualPaymentJpa> findPotentialDuplicates(
      @Param("applicationId") String applicationId,
      @Param("paymentMethod") String paymentMethod,
      @Param("currency") String currency,
      @Param("amount") BigDecimal amount,
      @Param("payerReference") String payerReference,
      @Param("externalReference") String externalReference,
      Pageable pageable);
}
