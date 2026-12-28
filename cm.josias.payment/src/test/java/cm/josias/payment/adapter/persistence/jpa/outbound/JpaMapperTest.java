package cm.josias.payment.adapter.persistence.jpa.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoDescription;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoReference;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class JpaMapperTest {

  private final JpaMapper mapper = Mappers.getMapper(JpaMapper.class);

  @Test
  void shouldMapDomainToJpaAndBack() {
    UUID id = UUID.randomUUID();
    Demo domain =
        Demo.of(
            DemoId.from(id),
            DemoName.from("Sample"),
            DemoReference.from("DEMO-123"),
            DemoDescription.from("Initial"));

    DemoJpa jpa = mapper.fromDomain(domain);
    Demo reconstituted = mapper.toDomain(jpa);

    assertThat(jpa.getId()).isEqualTo(id);
    assertThat(jpa.getName()).isEqualTo("Sample");
    assertThat(jpa.getReference()).isEqualTo("DEMO-123");
    assertThat(jpa.getDescription()).isEqualTo("Initial");
    assertThat(reconstituted).isEqualTo(domain);
    assertThat(reconstituted.getName()).isEqualTo(domain.getName());
    assertThat(reconstituted.getReference()).isEqualTo(domain.getReference());
    assertThat(reconstituted.getDescription()).isEqualTo(domain.getDescription());
  }

  @Test
  void shouldUpdateManagedEntityWithoutOverwritingIdentityVersionOrDeletedFlag() {
    UUID id = UUID.randomUUID();
    DemoJpa managed = new DemoJpa();
    managed.setId(id);
    managed.setName("Old");
    managed.setReference("DEMO-100");
    managed.setDescription("Old desc");
    managed.markAsNotDeleted();
    long initialVersion = managed.getVersion();

    Demo updated =
        Demo.reconstitute(
            DemoId.from(id),
            DemoName.from("New"),
            DemoReference.from("DEMO-100"),
            DemoDescription.from("New desc"));

    mapper.updateFromDomain(updated, managed);

    assertThat(managed.getId()).isEqualTo(id);
    assertThat(managed.getName()).isEqualTo("New");
    assertThat(managed.getReference()).isEqualTo("DEMO-100");
    assertThat(managed.getDescription()).isEqualTo("New desc");
    assertThat(managed.getVersion()).isEqualTo(initialVersion);
    assertThat(managed.isDeleted()).isFalse();
  }
}
