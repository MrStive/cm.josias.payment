package cm.josias.payment.adapter.persistence.jpa.outbound;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface PaymentProviderSpringRepository extends JpaRepository<PaymentProviderJpa, UUID> {

  Optional<PaymentProviderJpa> findByCodeAndEnvironment(String code, String environment);

  boolean existsByCodeAndEnvironment(String code, String environment);

  @Query(
      """
      SELECT p FROM PaymentProviderJpa p
      WHERE (:environment IS NULL OR p.environment = :environment)
        AND (:active IS NULL OR p.active = :active)
      ORDER BY p.code ASC, p.environment ASC
      """)
  List<PaymentProviderJpa> findFiltered(
      @Param("environment") String environment, @Param("active") Boolean active, Pageable pageable);

  @Query(
      """
      SELECT p FROM PaymentProviderJpa p
      WHERE p.environment = :environment
        AND p.active = true
      ORDER BY p.code ASC
      """)
  List<PaymentProviderJpa> findActiveByEnvironment(@Param("environment") String environment);
}
