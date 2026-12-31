package cm.josias.payment.adapter.persistence.jpa.outbound;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface RefundSpringRepository extends JpaRepository<RefundJpa, UUID> {

  Optional<RefundJpa> findByIdAndApplicationId(UUID id, String applicationId);

  @Query(
      """
      SELECT r FROM RefundJpa r
      WHERE r.applicationId = :applicationId
        AND (:originalPaymentId IS NULL OR r.originalPaymentId = :originalPaymentId)
        AND (:status IS NULL OR r.status = :status)
        AND (:executionMode IS NULL OR r.executionMode = :executionMode)
      ORDER BY r.requestedAt DESC, r.id ASC
      """)
  List<RefundJpa> findFilteredForApplication(
      @Param("applicationId") String applicationId,
      @Param("originalPaymentId") @Nullable UUID originalPaymentId,
      @Param("status") @Nullable String status,
      @Param("executionMode") @Nullable String executionMode,
      Pageable pageable);

  @Query(
      """
      SELECT r.amount FROM RefundJpa r
      WHERE r.applicationId = :applicationId
        AND r.originalPaymentType = :originalPaymentType
        AND r.originalPaymentId = :originalPaymentId
        AND r.status IN :statuses
      """)
  List<BigDecimal> findAmountsByOriginalPaymentAndStatusIn(
      @Param("applicationId") String applicationId,
      @Param("originalPaymentType") String originalPaymentType,
      @Param("originalPaymentId") UUID originalPaymentId,
      @Param("statuses") Collection<String> statuses);

  @Query(
      """
      SELECT COUNT(r) FROM RefundJpa r
      WHERE r.applicationId = :applicationId
        AND r.originalPaymentType = :originalPaymentType
        AND r.originalPaymentId = :originalPaymentId
        AND r.status = 'SUCCEEDED'
      """)
  long countConfirmedByOriginalPayment(
      @Param("applicationId") String applicationId,
      @Param("originalPaymentType") String originalPaymentType,
      @Param("originalPaymentId") UUID originalPaymentId);
}
