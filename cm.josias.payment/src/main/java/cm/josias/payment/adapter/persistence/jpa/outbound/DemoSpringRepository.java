package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.views.DemoView;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DemoSpringRepository extends JpaRepository<DemoJpa, UUID> {

  @Query(
      """
          SELECT
                t.id AS demoId,
                t.name AS name,
                t.reference AS reference,
                t.description AS description
          FROM DemoJpa t
          WHERE t.id = :demoId
      """)
  List<DemoView> findByIdAsView(@Param("demoId") UUID demoId);

  @Query(
      """
          SELECT
                t.id AS demoId,
                t.name AS name,
                t.reference AS reference,
                t.description AS description
          FROM DemoJpa t
      """)
  List<DemoView> findAllAsView(Pageable page);

  boolean existsByName(String name);

  boolean existsByNameAndIdNot(String name, UUID id);
}
