package cm.josias.payment.adapter.persistence.jdbc.outbound;

import cm.josias.payment.application.outbound.PaymentAuditLogger;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.audit.PaymentAuditEntry;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Append-only PostgreSQL JDBC repository for {@code t_payment_audit_log}. Exposes insert and
 * bounded query operations only — no update or delete methods exist.
 */
@RequiredArgsConstructor
public class JdbcPaymentAuditRepository implements PaymentAuditLogger, PaymentAuditQueryRepository {

  private static final String INSERT =
      """
      INSERT INTO t_payment_audit_log (
        c_id, c_application_id, c_entity_type, c_entity_id, c_action,
        c_actor_reference, c_actor_type, c_previous_state, c_new_state,
        c_reason, c_provider_reference, c_correlation_id, c_details, c_occurred_at
      )
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      """;

  private static final String BASE_SELECT =
      """
      SELECT c_id, c_application_id, c_entity_type, c_entity_id, c_action,
             c_actor_reference, c_actor_type, c_previous_state, c_new_state,
             c_reason, c_provider_reference, c_correlation_id, c_details, c_occurred_at
      FROM t_payment_audit_log
      """;

  private static final String SELECT_BY_ID_AND_APP =
      BASE_SELECT + " WHERE c_id = ? AND c_application_id = ?";

  private final JdbcTemplate jdbcTemplate;

  @Override
  public void log(PaymentAuditEntry entry) {
    jdbcTemplate.update(
        INSERT,
        entry.id(),
        entry.applicationId() == null ? null : entry.applicationId().value(),
        entry.entityType().name(),
        entry.entityId(),
        entry.action(),
        entry.actorReference(),
        entry.actorType().name(),
        entry.previousState(),
        entry.newState(),
        entry.reason(),
        entry.providerReference(),
        entry.correlationId(),
        entry.details(),
        Timestamp.from(entry.occurredAt()));
  }

  @Override
  public List<AuditLogView> findByApplication(
      ApplicationId applicationId,
      @Nullable PaymentEntityType entityType,
      @Nullable String entityId,
      PageSpec page) {
    return query(applicationId, entityType, entityId, page);
  }

  @Override
  public Optional<AuditLogView> findByIdAndApplication(UUID auditId, ApplicationId applicationId) {
    List<AuditLogView> rows =
        jdbcTemplate.query(
            SELECT_BY_ID_AND_APP,
            JdbcPaymentAuditRepository::mapRow,
            auditId,
            applicationId.value());
    return rows.stream().findFirst();
  }

  @Override
  public List<AuditLogView> findAllForAdmin(
      @Nullable ApplicationId applicationId,
      @Nullable PaymentEntityType entityType,
      @Nullable String entityId,
      PageSpec page) {
    return query(applicationId, entityType, entityId, page);
  }

  private List<AuditLogView> query(
      @Nullable ApplicationId applicationId,
      @Nullable PaymentEntityType entityType,
      @Nullable String entityId,
      PageSpec page) {
    StringBuilder sql = new StringBuilder(BASE_SELECT).append(" WHERE 1 = 1");
    List<Object> params = new ArrayList<>();
    if (applicationId != null) {
      sql.append(" AND c_application_id = ?");
      params.add(applicationId.value());
    }
    if (entityType != null) {
      sql.append(" AND c_entity_type = ?");
      params.add(entityType.name());
    }
    if (entityId != null) {
      sql.append(" AND c_entity_id = ?");
      params.add(entityId);
    }
    sql.append(" ORDER BY c_occurred_at DESC, c_id DESC LIMIT ? OFFSET ?");
    params.add(page.size());
    params.add((long) page.page() * page.size());
    return jdbcTemplate.query(sql.toString(), JdbcPaymentAuditRepository::mapRow, params.toArray());
  }

  private static AuditLogView mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new AuditLogView(
        rs.getObject("c_id", UUID.class),
        rs.getString("c_application_id"),
        rs.getString("c_entity_type"),
        rs.getString("c_entity_id"),
        rs.getString("c_action"),
        rs.getString("c_actor_reference"),
        rs.getString("c_actor_type"),
        rs.getString("c_previous_state"),
        rs.getString("c_new_state"),
        rs.getString("c_reason"),
        rs.getString("c_provider_reference"),
        rs.getString("c_correlation_id"),
        rs.getString("c_details"),
        rs.getTimestamp("c_occurred_at").toInstant());
  }
}
