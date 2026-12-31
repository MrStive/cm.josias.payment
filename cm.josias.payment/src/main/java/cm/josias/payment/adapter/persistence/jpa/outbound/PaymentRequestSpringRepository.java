package cm.josias.payment.adapter.persistence.jpa.outbound;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface PaymentRequestSpringRepository extends JpaRepository<PaymentRequestJpa, UUID> {

  Optional<PaymentRequestJpa> findByIdAndApplicationId(UUID id, String applicationId);

  @Query(
      """
      SELECT r FROM PaymentRequestJpa r
      WHERE r.applicationId = :applicationId
        AND r.externalReference = :externalReference
        AND r.status IN :statuses
      ORDER BY r.createdAt DESC, r.id ASC
      """)
  List<PaymentRequestJpa> findActiveByApplicationAndExternalReference(
      @Param("applicationId") String applicationId,
      @Param("externalReference") String externalReference,
      @Param("statuses") Collection<String> statuses);

  @Query(
      """
      SELECT r FROM PaymentRequestJpa r
      WHERE r.applicationId = :applicationId
        AND (:status IS NULL OR r.status = :status)
        AND (:externalReference IS NULL OR r.externalReference = :externalReference)
        AND (:payerReference IS NULL OR r.payerReference = :payerReference)
      ORDER BY r.createdAt DESC, r.id ASC
      """)
  List<PaymentRequestJpa> findFilteredForApplication(
      @Param("applicationId") String applicationId,
      @Param("status") @Nullable String status,
      @Param("externalReference") @Nullable String externalReference,
      @Param("payerReference") @Nullable String payerReference,
      Pageable pageable);

  @Query(
      """
      SELECT r FROM PaymentRequestJpa r
      WHERE r.status = 'OPEN'
        AND r.expiresAt <= :now
      ORDER BY r.expiresAt ASC, r.id ASC
      """)
  List<PaymentRequestJpa> findOverdueOpenRequests(@Param("now") Instant now, Pageable pageable);
}
