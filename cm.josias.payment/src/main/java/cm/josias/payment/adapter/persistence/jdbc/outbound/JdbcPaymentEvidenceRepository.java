package cm.josias.payment.adapter.persistence.jdbc.outbound;

import cm.josias.payment.application.outbound.PaymentEvidenceRepository;
import cm.josias.payment.application.views.PaymentEvidenceView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.manual.PaymentEvidence;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

/** Append-only JDBC repository for {@code t_payment_evidence} (P05). */
@RequiredArgsConstructor
public class JdbcPaymentEvidenceRepository implements PaymentEvidenceRepository {

  private static final String INSERT =
      """
      INSERT INTO t_payment_evidence (
        c_id, c_application_id, c_entity_type, c_entity_id,
        c_file_reference, c_file_type, c_uploaded_by, c_uploaded_at
      )
      VALUES (?, ?, ?, ?, ?, ?, ?, ?)
      """;

  private static final String SELECT_BY_ENTITY =
      """
      SELECT c_id, c_application_id, c_entity_type, c_entity_id,
             c_file_reference, c_file_type, c_uploaded_by, c_uploaded_at
      FROM t_payment_evidence
      WHERE c_application_id = ? AND c_entity_type = ? AND c_entity_id = ?
      ORDER BY c_uploaded_at ASC, c_id ASC
      """;

  private final JdbcTemplate jdbcTemplate;

  @Override
  public void append(PaymentEvidence e) {
    jdbcTemplate.update(
        INSERT,
        e.id(),
        e.applicationId().value(),
        e.entityType().name(),
        e.entityId(),
        e.fileReference(),
        e.fileType(),
        e.uploadedBy(),
        Timestamp.from(e.uploadedAt()));
  }

  @Override
  public List<PaymentEvidenceView> findByEntity(
      ApplicationId applicationId, PaymentEntityType entityType, String entityId) {
    return jdbcTemplate.query(
        SELECT_BY_ENTITY,
        JdbcPaymentEvidenceRepository::mapRow,
        applicationId.value(),
        entityType.name(),
        entityId);
  }

  private static PaymentEvidenceView mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new PaymentEvidenceView(
        rs.getObject("c_id", UUID.class),
        rs.getString("c_application_id"),
        rs.getString("c_entity_type"),
        rs.getString("c_entity_id"),
        rs.getString("c_file_reference"),
        rs.getString("c_file_type"),
        rs.getString("c_uploaded_by"),
        rs.getTimestamp("c_uploaded_at").toInstant());
  }
}
