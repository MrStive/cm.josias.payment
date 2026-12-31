package cm.josias.payment.data;

import cm.josias.payment.PaymentApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Tag("data")
@ActiveProfiles("data")
@SpringBootTest(classes = PaymentApplication.class)
public abstract class AbstractPostgresDataTest {

  private static final PostgreSQLContainer POSTGRES;

  static {
    POSTGRES =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))
            .withDatabaseName("payment")
            .withUsername("payment")
            .withPassword("payment");
    POSTGRES.start();
    Runtime.getRuntime().addShutdownHook(new Thread(POSTGRES::stop));
  }

  @Autowired protected JdbcTemplate jdbcTemplate;

  @DynamicPropertySource
  static void registerDataSourceProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
  }

  @BeforeEach
  void cleanTables() {
    jdbcTemplate.update("DELETE FROM t_reconciliation_anomaly");
    jdbcTemplate.update("DELETE FROM t_refund");
    jdbcTemplate.update("DELETE FROM t_payment_evidence");
    jdbcTemplate.update("DELETE FROM t_manual_payment_correction");
    jdbcTemplate.update("DELETE FROM t_manual_payment");
    jdbcTemplate.update("DELETE FROM t_payment_notification");
    jdbcTemplate.update("DELETE FROM t_payment_transaction");
    jdbcTemplate.update("DELETE FROM t_payment_request");
    jdbcTemplate.update("DELETE FROM t_inbox_event");
    jdbcTemplate.update("DELETE FROM t_domain_event_outbox");
    jdbcTemplate.update("DELETE FROM t_idempotency_key");
    jdbcTemplate.update("DELETE FROM t_payment_audit_log");
    jdbcTemplate.update("DELETE FROM t_payment_status_history");
    jdbcTemplate.update("DELETE FROM t_payment_provider");
  }
}
