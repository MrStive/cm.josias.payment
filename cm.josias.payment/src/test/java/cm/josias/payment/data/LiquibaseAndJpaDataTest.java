package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class LiquibaseAndJpaDataTest extends AbstractPostgresDataTest {

  @Test
  void shouldCreateCoreTablesAndDropLegacyDemoTableViaLiquibase() {
    List<String> tables =
        jdbcTemplate.queryForList(
            """
            SELECT table_name
            FROM information_schema.tables
            WHERE table_schema = 'public'
            """,
            String.class);

    assertThat(tables)
        .doesNotContain("t_demo")
        .contains(
            "t_payment_request",
            "t_payment_transaction",
            "t_payment_notification",
            "t_manual_payment",
            "t_manual_payment_correction",
            "t_payment_evidence",
            "t_refund",
            "t_reconciliation_anomaly",
            "t_inbox_event",
            "t_domain_event_outbox",
            "t_idempotency_key",
            "t_payment_audit_log",
            "t_payment_status_history",
            "t_payment_provider");
  }
}
