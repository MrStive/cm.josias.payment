package cm.josias.payment.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import cm.josias.payment.domain.demo.DemoReference;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LiquibaseAndJpaDataTest extends AbstractPostgresDataTest {

  @Autowired private DemoRepository demoRepository;

  @Test
  void shouldCreateCoreTablesViaLiquibaseFromEmptyDatabase() {
    List<String> tables =
        jdbcTemplate.queryForList(
            """
            SELECT table_name
            FROM information_schema.tables
            WHERE table_schema = 'public'
            """,
            String.class);

    assertThat(tables)
        .contains(
            "t_demo",
            "t_inbox_event",
            "t_domain_event_outbox",
            "t_idempotency_key",
            "t_payment_audit_log",
            "t_payment_status_history",
            "t_payment_provider");
  }

  @Test
  void shouldPersistLoadUpdateAndListDemosWithPagination() {
    UUID id1 = UUID.fromString("10000000-0000-4000-8000-000000000001");
    UUID id2 = UUID.fromString("10000000-0000-4000-8000-000000000002");

    Demo first =
        Demo.of(
            DemoId.from(id1),
            DemoName.from("FirstDemo"),
            DemoReference.from("DEMO-001"),
            DemoDescription.from("Initial 1"));
    Demo second =
        Demo.of(
            DemoId.from(id2),
            DemoName.from("SecondDemo"),
            DemoReference.from("DEMO-002"),
            DemoDescription.from("Initial 2"));

    demoRepository.insert(first);
    demoRepository.insert(second);

    assertThat(demoRepository.existsById(DemoId.from(id1))).isTrue();
    assertThat(demoRepository.existsByName(DemoName.from("FirstDemo"))).isTrue();
    assertThat(demoRepository.existsByNameAndIdNot(DemoName.from("FirstDemo"), DemoId.from(id1)))
        .isFalse();
    assertThat(demoRepository.existsByNameAndIdNot(DemoName.from("FirstDemo"), DemoId.from(id2)))
        .isTrue();

    DemoView view = demoRepository.loadAsView(DemoId.from(id1));
    assertThat(view.getDemoId()).isEqualTo(id1);
    assertThat(view.getName()).isEqualTo("FirstDemo");
    assertThat(view.getReference()).isEqualTo("DEMO-001");
    assertThat(view.getDescription()).isEqualTo("Initial 1");

    List<DemoView> page0 = demoRepository.loadAllAsView(new PageSpec(0, 1));
    assertThat(page0).hasSize(1);
    assertThat(page0.getFirst().getDemoId()).isEqualTo(id1);

    List<DemoView> page1 = demoRepository.loadAllAsView(new PageSpec(1, 1));
    assertThat(page1).hasSize(1);
    assertThat(page1.getFirst().getDemoId()).isEqualTo(id2);

    Demo loaded = demoRepository.load(DemoId.from(id1));
    loaded.update(DemoName.from("FirstDemoRenamed"), DemoDescription.from("Updated 1"));
    Demo updated = demoRepository.update(loaded);

    assertThat(updated.getName().value()).isEqualTo("FirstDemoRenamed");
    assertThat(updated.getDescription().value()).isEqualTo("Updated 1");

    Long version =
        jdbcTemplate.queryForObject("SELECT c_version FROM t_demo WHERE c_id = ?", Long.class, id1);
    assertThat(version).isGreaterThan(0L);
  }

  @Test
  void shouldSoftDeleteDemoAndExcludeItFromJpaAndFilteredNativeQueries() {
    UUID id = UUID.fromString("20000000-0000-4000-8000-000000000001");
    Demo demo =
        Demo.of(
            DemoId.from(id),
            DemoName.from("SoftDeleteTarget"),
            DemoReference.from("DEMO-900"),
            DemoDescription.from("Will be soft-deleted"));

    demoRepository.insert(demo);
    demoRepository.delete(DemoId.from(id));

    assertThatThrownBy(() -> demoRepository.load(DemoId.from(id)))
        .isInstanceOf(DemoNotFoundException.class);
    assertThatThrownBy(() -> demoRepository.loadAsView(DemoId.from(id)))
        .isInstanceOf(DemoNotFoundException.class);
    assertThat(demoRepository.existsByName(DemoName.from("SoftDeleteTarget"))).isFalse();
    assertThat(demoRepository.loadAllAsView(new PageSpec(0, 10))).isEmpty();

    Boolean deletedFlag =
        jdbcTemplate.queryForObject(
            "SELECT c_deleted FROM t_demo WHERE c_id = ?", Boolean.class, id);
    Integer activeCount =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM t_demo WHERE c_id = ? AND c_deleted = false", Integer.class, id);

    assertThat(deletedFlag).isTrue();
    assertThat(activeCount).isZero();
  }
}
