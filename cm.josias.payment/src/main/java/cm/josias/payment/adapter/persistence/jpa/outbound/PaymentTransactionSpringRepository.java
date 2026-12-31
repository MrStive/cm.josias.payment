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

interface PaymentTransactionSpringRepository extends JpaRepository<PaymentTransactionJpa, UUID> {

  Optional<PaymentTransactionJpa> findByIdAndApplicationId(UUID id, String applicationId);

  Optional<PaymentTransactionJpa> findByProviderCodeAndProviderTransactionId(
      String providerCode, String providerTransactionId);

  Optional<PaymentTransactionJpa> findByProviderCodeAndInternalReference(
      String providerCode, String internalReference);

  @Query(
      """
      SELECT COUNT(t) FROM PaymentTransactionJpa t
      WHERE t.paymentRequestId = :paymentRequestId
        AND t.status IN :statuses
      """)
  long countByPaymentRequestIdAndStatusIn(
      @Param("paymentRequestId") UUID paymentRequestId,
      @Param("statuses") Collection<String> statuses);

  @Query(
      """
      SELECT t FROM PaymentTransactionJpa t
      WHERE t.applicationId = :applicationId
        AND t.paymentRequestId = :paymentRequestId
      ORDER BY t.initiatedAt ASC, t.id ASC
      """)
  List<PaymentTransactionJpa> findByApplicationAndPaymentRequest(
      @Param("applicationId") String applicationId,
      @Param("paymentRequestId") UUID paymentRequestId);

  @Query(
      """
      SELECT t FROM PaymentTransactionJpa t
      WHERE t.applicationId = :applicationId
        AND (:paymentRequestId IS NULL OR t.paymentRequestId = :paymentRequestId)
        AND (:status IS NULL OR t.status = :status)
        AND (:paymentMethod IS NULL OR t.paymentMethod = :paymentMethod)
        AND (:providerCode IS NULL OR t.providerCode = :providerCode)
      ORDER BY t.initiatedAt DESC, t.id ASC
      """)
  List<PaymentTransactionJpa> findFilteredForApplication(
      @Param("applicationId") String applicationId,
      @Param("paymentRequestId") @Nullable UUID paymentRequestId,
      @Param("status") @Nullable String status,
      @Param("paymentMethod") @Nullable String paymentMethod,
      @Param("providerCode") @Nullable String providerCode,
      Pageable pageable);

  @Query(
      """
      SELECT t FROM PaymentTransactionJpa t
      WHERE t.providerCode = :providerCode
        AND t.initiatedAt >= :fromInclusive
        AND t.initiatedAt < :toExclusive
      ORDER BY t.initiatedAt ASC, t.id ASC
      """)
  List<PaymentTransactionJpa> findByProviderAndInitiatedBetween(
      @Param("providerCode") String providerCode,
      @Param("fromInclusive") Instant fromInclusive,
      @Param("toExclusive") Instant toExclusive);

  @Query(
      """
      SELECT t FROM PaymentTransactionJpa t
      WHERE t.status = 'PENDING'
      ORDER BY t.uncertain DESC, t.initiatedAt ASC, t.id ASC
      """)
  List<PaymentTransactionJpa> findPendingTransactions(Pageable pageable);
}
