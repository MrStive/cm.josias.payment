package cm.josias.payment.adapter.persistence.jdbc.outbound;

import cm.josias.payment.application.outbound.PaymentNotificationRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.PaymentNotificationView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.notification.NotificationStatus;
import cm.josias.payment.domain.notification.PaymentNotification;
import cm.josias.payment.domain.notification.PaymentNotificationId;
import cm.josias.payment.domain.notification.PaymentNotificationNotFoundException;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.transaction.PaymentTransactionId;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * JDBC repository for {@code t_payment_notification} (P06). Raw webhook payloads are stored before
 * signature verification and never include authentication headers.
 */
@RequiredArgsConstructor
public class JdbcPaymentNotificationRepository implements PaymentNotificationRepository {

  private static final String INSERT =
      """
      INSERT INTO t_payment_notification (
        c_id, c_provider_code, c_provider_environment, c_provider_event_id, c_event_type,
        c_provider_transaction_id, c_provider_reference, c_internal_reference,
        c_transaction_id, c_application_id, c_reported_status, c_reported_amount,
        c_reported_currency, c_authenticated, c_status, c_payload_hash, c_raw_payload,
        c_failure_reason, c_attempts, c_received_at, c_processed_at, c_updated_at
      )
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      """;

  private static final String UPDATE =
      """
      UPDATE t_payment_notification
      SET c_provider_event_id = ?,
          c_event_type = ?,
          c_provider_transaction_id = ?,
          c_provider_reference = ?,
          c_internal_reference = ?,
          c_transaction_id = ?,
          c_application_id = ?,
          c_reported_status = ?,
          c_reported_amount = ?,
          c_reported_currency = ?,
          c_authenticated = ?,
          c_status = ?,
          c_failure_reason = ?,
          c_attempts = ?,
          c_processed_at = ?,
          c_updated_at = ?
      WHERE c_id = ?
      """;

  private static final String SELECT_COLUMNS =
      """
      SELECT c_id, c_provider_code, c_provider_environment, c_provider_event_id, c_event_type,
             c_provider_transaction_id, c_provider_reference, c_internal_reference,
             c_transaction_id, c_application_id, c_reported_status, c_reported_amount,
             c_reported_currency, c_authenticated, c_status, c_payload_hash, c_raw_payload,
             c_failure_reason, c_attempts, c_received_at, c_processed_at, c_updated_at
      FROM t_payment_notification
      """;

  private static final String SELECT_BY_ID = SELECT_COLUMNS + " WHERE c_id = ?";

  private static final String EXISTS_ACTIVE_EVENT =
      """
      SELECT COUNT(1)
      FROM t_payment_notification
      WHERE c_provider_code = ?
        AND c_provider_event_id = ?
        AND c_authenticated = true
        AND c_status IN ('RECEIVED', 'PROCESSED', 'QUARANTINED')
        AND c_id <> ?
      """;

  private final JdbcTemplate jdbcTemplate;

  @Override
  public void insert(PaymentNotification n) {
    jdbcTemplate.update(
        INSERT,
        n.getId().value(),
        n.getProviderCode().value(),
        n.getProviderEnvironment().name(),
        n.getProviderEventId(),
        n.getEventType(),
        n.getProviderTransactionId(),
        n.getProviderReference(),
        n.getInternalReference(),
        n.getTransactionId() == null ? null : n.getTransactionId().value(),
        n.getApplicationId() == null ? null : n.getApplicationId().value(),
        n.getReportedStatus(),
        n.getReportedAmount() == null ? null : n.getReportedAmount().amount(),
        n.getReportedAmount() == null ? null : n.getReportedAmount().currency().value(),
        n.isAuthenticated(),
        n.getStatus().name(),
        n.getPayloadHash(),
        n.getRawPayload(),
        n.getFailureReason(),
        n.getAttempts(),
        Timestamp.from(n.getReceivedAt()),
        n.getProcessedAt() == null ? null : Timestamp.from(n.getProcessedAt()),
        Timestamp.from(n.getUpdatedAt()));
  }

  @Override
  public void update(PaymentNotification n) {
    try {
      int updated =
          jdbcTemplate.update(
              UPDATE,
              n.getProviderEventId(),
              n.getEventType(),
              n.getProviderTransactionId(),
              n.getProviderReference(),
              n.getInternalReference(),
              n.getTransactionId() == null ? null : n.getTransactionId().value(),
              n.getApplicationId() == null ? null : n.getApplicationId().value(),
              n.getReportedStatus(),
              n.getReportedAmount() == null ? null : n.getReportedAmount().amount(),
              n.getReportedAmount() == null ? null : n.getReportedAmount().currency().value(),
              n.isAuthenticated(),
              n.getStatus().name(),
              n.getFailureReason(),
              n.getAttempts(),
              n.getProcessedAt() == null ? null : Timestamp.from(n.getProcessedAt()),
              Timestamp.from(n.getUpdatedAt()),
              n.getId().value());
      if (updated == 0) {
        throw new PaymentNotificationNotFoundException();
      }
    } catch (DuplicateKeyException ex) {
      throw new DuplicateProviderEventException("duplicate provider event detected", ex);
    } catch (DataAccessException ex) {
      if (isUniqueViolation(ex)) {
        throw new DuplicateProviderEventException("duplicate provider event detected", ex);
      }
      throw ex;
    }
  }

  @Override
  public Optional<PaymentNotification> findById(PaymentNotificationId id) {
    List<PaymentNotification> rows =
        jdbcTemplate.query(SELECT_BY_ID, JdbcPaymentNotificationRepository::mapDomain, id.value());
    return rows.stream().findFirst();
  }

  @Override
  public PaymentNotification load(PaymentNotificationId id) {
    return findById(id).orElseThrow(PaymentNotificationNotFoundException::new);
  }

  @Override
  public boolean existsActiveOrProcessedEvent(
      ProviderCode providerCode, String providerEventId, PaymentNotificationId excludeId) {
    Integer count =
        jdbcTemplate.queryForObject(
            EXISTS_ACTIVE_EVENT,
            Integer.class,
            providerCode.value(),
            providerEventId,
            excludeId.value());
    return count != null && count > 0;
  }

  @Override
  public List<PaymentNotificationView> findAll(
      @Nullable ProviderCode providerCode, @Nullable NotificationStatus status, PageSpec page) {
    StringBuilder sql = new StringBuilder(SELECT_COLUMNS).append(" WHERE 1 = 1");
    List<Object> params = new ArrayList<>();
    if (providerCode != null) {
      sql.append(" AND c_provider_code = ?");
      params.add(providerCode.value());
    }
    if (status != null) {
      sql.append(" AND c_status = ?");
      params.add(status.name());
    }
    sql.append(" ORDER BY c_received_at DESC, c_id DESC LIMIT ? OFFSET ?");
    params.add(page.size());
    params.add((long) page.page() * page.size());
    return jdbcTemplate.query(
        sql.toString(), JdbcPaymentNotificationRepository::mapView, params.toArray());
  }

  private static PaymentNotification mapDomain(ResultSet rs, int rowNum) throws SQLException {
    UUID txId = rs.getObject("c_transaction_id", UUID.class);
    String appId = rs.getString("c_application_id");
    BigDecimal rawAmount = rs.getBigDecimal("c_reported_amount");
    String rawCurrency = rs.getString("c_reported_currency");
    Money reportedAmount =
        (rawAmount != null && rawCurrency != null && !rawCurrency.isBlank())
            ? Money.nonNegative(rawAmount, CurrencyCode.of(rawCurrency))
            : null;
    Timestamp processedAt = rs.getTimestamp("c_processed_at");
    return PaymentNotification.rehydrate(
        PaymentNotificationId.of(rs.getObject("c_id", UUID.class)),
        ProviderCode.of(rs.getString("c_provider_code")),
        ProviderEnvironment.valueOf(rs.getString("c_provider_environment")),
        rs.getString("c_provider_event_id"),
        rs.getString("c_event_type"),
        rs.getString("c_provider_transaction_id"),
        rs.getString("c_provider_reference"),
        rs.getString("c_internal_reference"),
        txId == null ? null : PaymentTransactionId.of(txId),
        appId == null ? null : ApplicationId.of(appId),
        rs.getString("c_reported_status"),
        reportedAmount,
        rs.getBoolean("c_authenticated"),
        NotificationStatus.valueOf(rs.getString("c_status")),
        rs.getString("c_payload_hash"),
        rs.getString("c_raw_payload"),
        rs.getString("c_failure_reason"),
        rs.getInt("c_attempts"),
        rs.getTimestamp("c_received_at").toInstant(),
        processedAt == null ? null : processedAt.toInstant(),
        rs.getTimestamp("c_updated_at").toInstant());
  }

  private static PaymentNotificationView mapView(ResultSet rs, int rowNum) throws SQLException {
    Timestamp processedAt = rs.getTimestamp("c_processed_at");
    return new PaymentNotificationView(
        rs.getObject("c_id", UUID.class),
        rs.getString("c_provider_code"),
        rs.getString("c_provider_environment"),
        rs.getString("c_provider_event_id"),
        rs.getString("c_event_type"),
        rs.getString("c_provider_transaction_id"),
        rs.getString("c_provider_reference"),
        rs.getString("c_internal_reference"),
        rs.getObject("c_transaction_id", UUID.class),
        rs.getString("c_application_id"),
        rs.getString("c_reported_status"),
        rs.getBigDecimal("c_reported_amount"),
        rs.getString("c_reported_currency"),
        rs.getBoolean("c_authenticated"),
        rs.getString("c_status"),
        rs.getString("c_failure_reason"),
        rs.getInt("c_attempts"),
        rs.getTimestamp("c_received_at").toInstant(),
        processedAt == null ? null : processedAt.toInstant(),
        rs.getTimestamp("c_updated_at").toInstant());
  }

  private static boolean isUniqueViolation(Throwable throwable) {
    Throwable current = throwable;
    while (current != null) {
      if (current instanceof SQLException sqlEx && "23505".equals(sqlEx.getSQLState())) {
        return true;
      }
      String msg = current.getMessage();
      if (msg != null && msg.contains("uk_payment_notif_provider_event")) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }
}
