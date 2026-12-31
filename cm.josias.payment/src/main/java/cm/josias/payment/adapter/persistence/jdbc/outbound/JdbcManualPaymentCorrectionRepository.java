package cm.josias.payment.adapter.persistence.jdbc.outbound;

import cm.josias.payment.application.outbound.ManualPaymentCorrectionRepository;
import cm.josias.payment.application.views.ManualPaymentCorrectionView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.manual.ManualPaymentCorrection;
import cm.josias.payment.domain.manual.ManualPaymentId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

/** Append-only JDBC repository for {@code t_manual_payment_correction} (P05). */
@RequiredArgsConstructor
public class JdbcManualPaymentCorrectionRepository implements ManualPaymentCorrectionRepository {

  private static final String INSERT =
      """
      INSERT INTO t_manual_payment_correction (
        c_id, c_manual_payment_id, c_application_id, c_reason, c_corrected_by,
        c_previous_values, c_new_values, c_corrected_at
      )
      VALUES (?, ?, ?, ?, ?, ?, ?, ?)
      """;

  private static final String SELECT_BY_PAYMENT =
      """
      SELECT c_id, c_manual_payment_id, c_application_id, c_reason, c_corrected_by,
             c_previous_values, c_new_values, c_corrected_at
      FROM t_manual_payment_correction
      WHERE c_application_id = ? AND c_manual_payment_id = ?
      ORDER BY c_corrected_at ASC, c_id ASC
      """;

  private final JdbcTemplate jdbcTemplate;

  @Override
  public void append(ManualPaymentCorrection c) {
    jdbcTemplate.update(
        INSERT,
        c.id(),
        c.manualPaymentId().value(),
        c.applicationId().value(),
        c.reason(),
        c.correctedBy(),
        c.previousValues(),
        c.newValues(),
        Timestamp.from(c.correctedAt()));
  }

  @Override
  public List<ManualPaymentCorrectionView> findByManualPayment(
      ApplicationId applicationId, ManualPaymentId manualPaymentId) {
    return jdbcTemplate.query(
        SELECT_BY_PAYMENT,
        JdbcManualPaymentCorrectionRepository::mapRow,
        applicationId.value(),
        manualPaymentId.value());
  }

  private static ManualPaymentCorrectionView mapRow(ResultSet rs, int rowNum) throws SQLException {
    return new ManualPaymentCorrectionView(
        rs.getObject("c_id", UUID.class),
        rs.getObject("c_manual_payment_id", UUID.class),
        rs.getString("c_application_id"),
        rs.getString("c_reason"),
        rs.getString("c_corrected_by"),
        rs.getString("c_previous_values"),
        rs.getString("c_new_values"),
        rs.getTimestamp("c_corrected_at").toInstant());
  }
}
