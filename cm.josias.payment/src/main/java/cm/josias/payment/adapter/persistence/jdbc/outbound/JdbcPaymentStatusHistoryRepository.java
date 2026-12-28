package cm.josias.payment.adapter.persistence.jdbc.outbound;

import cm.josias.payment.application.outbound.PaymentStatusHistoryRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.StatusHistoryView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import cm.josias.payment.domain.history.PaymentStatusChange;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Append-only PostgreSQL JDBC repository for {@code t_payment_status_history}. Never mutates or
 * deletes historical rows.
 */
@RequiredArgsConstructor
public class JdbcPaymentStatusHistoryRepository implements PaymentStatusHistoryRepository {

  private static final String INSERT =
      """
      INSERT INTO t_payment_status_history (
        c_id, c_application_id, c_entity_type, c_entity_id, c_previous_status,
        c_new_status, c_source, c_notification_reference, c_reason, c_actor_reference,
        c_changed_at
      )
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      """;

  private static final String SELECT_BY_ENTITY =
      """
      SELECT c_id, c_application_id, c_entity_type, c_entity_id, c_previous_status,
             c_new_status, c_source, c_notification_reference, c_reason, c_actor_reference,
             c_changed_at
      FROM t_payment_status_history
      WHERE c_application_id = ? AND c_entity_type = ? AND c_entity_id = ?
      ORDER BY c_changed_at ASC, c_id ASC
      LIMIT ? OFFSET ?
      """;

  private final JdbcTemplate jdbcTemplate;

  @Override
  public void append(PaymentStatusChange change) {
    jdbcTemplate.update(
        INSERT,
        change.id(),
        change.applicationId() == null ? null : change.applicationId().value(),
        change.entityType().name(),
        change.entityId(),
        change.previousStatus(),
        change.newStatus(),
        change.source(),
        change.notificationReference(),
        change.reason(),
        change.actorReference(),
        Timestamp.from(change.changedAt()));
  }

  @Override
  public List<StatusHistoryView> findByEntity(
      ApplicationId applicationId, PaymentEntityType entityType, String entityId, PageSpec page) {
    return jdbcTemplate.query(
        SELECT_BY_ENTITY,
        JdbcPaymentStatusHistoryRepository::mapRow,
        applicationId.value(),
        entityType.name(),
        entityId,
        page.size(),
        (long) page.page() * page.size());
  }

  private static StatusHistoryView mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new StatusHistoryView(
        rs.getObject("c_id", UUID.class),
        rs.getString("c_application_id"),
        rs.getString("c_entity_type"),
        rs.getString("c_entity_id"),
        rs.getString("c_previous_status"),
        rs.getString("c_new_status"),
        rs.getString("c_source"),
        rs.getString("c_notification_reference"),
        rs.getString("c_reason"),
        rs.getString("c_actor_reference"),
        rs.getTimestamp("c_changed_at").toInstant());
  }
}
