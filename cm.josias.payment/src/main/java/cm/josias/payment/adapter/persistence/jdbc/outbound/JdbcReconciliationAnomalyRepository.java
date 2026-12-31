package cm.josias.payment.adapter.persistence.jdbc.outbound;

import cm.josias.payment.application.outbound.ReconciliationAnomalyRepository;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.application.views.ReconciliationAnomalyView;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.CurrencyCode;
import cm.josias.payment.domain.common.Money;
import cm.josias.payment.domain.provider.ProviderCode;
import cm.josias.payment.domain.provider.ProviderEnvironment;
import cm.josias.payment.domain.reconciliation.AnomalyResolutionStatus;
import cm.josias.payment.domain.reconciliation.AnomalyType;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomaly;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyId;
import cm.josias.payment.domain.reconciliation.ReconciliationAnomalyNotFoundException;
import cm.josias.payment.domain.reconciliation.ReconciliationSource;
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
import org.springframework.jdbc.core.JdbcTemplate;

@RequiredArgsConstructor
public class JdbcReconciliationAnomalyRepository implements ReconciliationAnomalyRepository {

  private static final String INSERT =
      """
      INSERT INTO t_reconciliation_anomaly (
        c_id, c_provider_code, c_provider_environment, c_application_id, c_transaction_id,
        c_internal_reference, c_provider_transaction_id, c_anomaly_type, c_source,
        c_expected_amount, c_expected_currency, c_provider_amount, c_provider_currency,
        c_internal_status, c_provider_status, c_details, c_resolution_status,
        c_resolved_by, c_resolution_notes, c_detected_at, c_resolved_at, c_updated_at
      )
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      """;

  private static final String UPDATE =
      """
      UPDATE t_reconciliation_anomaly
      SET c_resolution_status = ?,
          c_resolved_by = ?,
          c_resolution_notes = ?,
          c_resolved_at = ?,
          c_updated_at = ?
      WHERE c_id = ?
      """;

  private static final String SELECT_COLUMNS =
      """
      SELECT c_id, c_provider_code, c_provider_environment, c_application_id, c_transaction_id,
             c_internal_reference, c_provider_transaction_id, c_anomaly_type, c_source,
             c_expected_amount, c_expected_currency, c_provider_amount, c_provider_currency,
             c_internal_status, c_provider_status, c_details, c_resolution_status,
             c_resolved_by, c_resolution_notes, c_detected_at, c_resolved_at, c_updated_at
      FROM t_reconciliation_anomaly
      """;

  private static final String SELECT_BY_ID = SELECT_COLUMNS + " WHERE c_id = ?";

  private final JdbcTemplate jdbcTemplate;

  @Override
  public void insert(ReconciliationAnomaly a) {
    jdbcTemplate.update(
        INSERT,
        a.getId().value(),
        a.getProviderCode().value(),
        a.getProviderEnvironment().name(),
        a.getApplicationId() == null ? null : a.getApplicationId().value(),
        a.getTransactionId() == null ? null : a.getTransactionId().value(),
        a.getInternalReference(),
        a.getProviderTransactionId(),
        a.getAnomalyType().name(),
        a.getSource().name(),
        a.getExpectedAmount() == null ? null : a.getExpectedAmount().amount(),
        a.getExpectedAmount() == null ? null : a.getExpectedAmount().currency().value(),
        a.getProviderAmount() == null ? null : a.getProviderAmount().amount(),
        a.getProviderAmount() == null ? null : a.getProviderAmount().currency().value(),
        a.getInternalStatus(),
        a.getProviderStatus(),
        a.getDetails(),
        a.getResolutionStatus().name(),
        a.getResolvedBy() == null ? null : a.getResolvedBy().value(),
        a.getResolutionNotes() == null ? null : a.getResolutionNotes().value(),
        Timestamp.from(a.getDetectedAt()),
        a.getResolvedAt() == null ? null : Timestamp.from(a.getResolvedAt()),
        Timestamp.from(a.getUpdatedAt()));
  }

  @Override
  public void update(ReconciliationAnomaly a) {
    int updated =
        jdbcTemplate.update(
            UPDATE,
            a.getResolutionStatus().name(),
            a.getResolvedBy() == null ? null : a.getResolvedBy().value(),
            a.getResolutionNotes() == null ? null : a.getResolutionNotes().value(),
            a.getResolvedAt() == null ? null : Timestamp.from(a.getResolvedAt()),
            Timestamp.from(a.getUpdatedAt()),
            a.getId().value());
    if (updated == 0) {
      throw new ReconciliationAnomalyNotFoundException();
    }
  }

  @Override
  public Optional<ReconciliationAnomaly> findById(ReconciliationAnomalyId id) {
    return jdbcTemplate
        .query(SELECT_BY_ID, JdbcReconciliationAnomalyRepository::mapDomain, id.value())
        .stream()
        .findFirst();
  }

  @Override
  public ReconciliationAnomaly load(ReconciliationAnomalyId id) {
    return findById(id).orElseThrow(ReconciliationAnomalyNotFoundException::new);
  }

  @Override
  public List<ReconciliationAnomalyView> findAll(
      @Nullable ProviderCode providerCode,
      @Nullable AnomalyType anomalyType,
      @Nullable AnomalyResolutionStatus resolutionStatus,
      PageSpec page) {
    StringBuilder sql = new StringBuilder(SELECT_COLUMNS).append(" WHERE 1 = 1");
    List<Object> params = new ArrayList<>();
    if (providerCode != null) {
      sql.append(" AND c_provider_code = ?");
      params.add(providerCode.value());
    }
    if (anomalyType != null) {
      sql.append(" AND c_anomaly_type = ?");
      params.add(anomalyType.name());
    }
    if (resolutionStatus != null) {
      sql.append(" AND c_resolution_status = ?");
      params.add(resolutionStatus.name());
    }
    sql.append(" ORDER BY c_detected_at DESC, c_id DESC LIMIT ? OFFSET ?");
    params.add(page.size());
    params.add((long) page.page() * page.size());
    return jdbcTemplate.query(
        sql.toString(), JdbcReconciliationAnomalyRepository::mapView, params.toArray());
  }

  private static ReconciliationAnomaly mapDomain(ResultSet rs, int rowNum) throws SQLException {
    String appId = rs.getString("c_application_id");
    UUID txId = rs.getObject("c_transaction_id", UUID.class);
    Money expected =
        moneyOrNull(rs.getBigDecimal("c_expected_amount"), rs.getString("c_expected_currency"));
    Money provider =
        moneyOrNull(rs.getBigDecimal("c_provider_amount"), rs.getString("c_provider_currency"));
    Timestamp resolvedAt = rs.getTimestamp("c_resolved_at");
    return ReconciliationAnomaly.rehydrate(
        ReconciliationAnomalyId.of(rs.getObject("c_id", UUID.class)),
        ProviderCode.of(rs.getString("c_provider_code")),
        ProviderEnvironment.valueOf(rs.getString("c_provider_environment")),
        appId == null ? null : ApplicationId.of(appId),
        txId == null ? null : PaymentTransactionId.of(txId),
        rs.getString("c_internal_reference"),
        rs.getString("c_provider_transaction_id"),
        AnomalyType.valueOf(rs.getString("c_anomaly_type")),
        ReconciliationSource.valueOf(rs.getString("c_source")),
        expected,
        provider,
        rs.getString("c_internal_status"),
        rs.getString("c_provider_status"),
        rs.getString("c_details"),
        AnomalyResolutionStatus.valueOf(rs.getString("c_resolution_status")),
        rs.getString("c_resolved_by"),
        rs.getString("c_resolution_notes"),
        rs.getTimestamp("c_detected_at").toInstant(),
        resolvedAt == null ? null : resolvedAt.toInstant(),
        rs.getTimestamp("c_updated_at").toInstant());
  }

  private static ReconciliationAnomalyView mapView(ResultSet rs, int rowNum) throws SQLException {
    Timestamp resolvedAt = rs.getTimestamp("c_resolved_at");
    return new ReconciliationAnomalyView(
        rs.getObject("c_id", UUID.class),
        rs.getString("c_provider_code"),
        rs.getString("c_provider_environment"),
        rs.getString("c_application_id"),
        rs.getObject("c_transaction_id", UUID.class),
        rs.getString("c_internal_reference"),
        rs.getString("c_provider_transaction_id"),
        rs.getString("c_anomaly_type"),
        rs.getString("c_source"),
        rs.getBigDecimal("c_expected_amount"),
        rs.getString("c_expected_currency"),
        rs.getBigDecimal("c_provider_amount"),
        rs.getString("c_provider_currency"),
        rs.getString("c_internal_status"),
        rs.getString("c_provider_status"),
        rs.getString("c_details"),
        rs.getString("c_resolution_status"),
        rs.getString("c_resolved_by"),
        rs.getString("c_resolution_notes"),
        rs.getTimestamp("c_detected_at").toInstant(),
        resolvedAt == null ? null : resolvedAt.toInstant(),
        rs.getTimestamp("c_updated_at").toInstant());
  }

  @Nullable
  private static Money moneyOrNull(@Nullable BigDecimal amount, @Nullable String currency) {
    if (amount == null || currency == null || currency.isBlank()) {
      return null;
    }
    return Money.nonNegative(amount, CurrencyCode.of(currency));
  }
}
