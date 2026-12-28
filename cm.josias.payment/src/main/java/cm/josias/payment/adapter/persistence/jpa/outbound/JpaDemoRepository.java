package cm.josias.payment.adapter.persistence.jpa.outbound;

import cm.josias.payment.application.outbound.DemoRepository;
import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

class JpaDemoRepository implements DemoRepository {

  private final DemoSpringRepository demoSpringRepository;
  private final JpaMapper jpaMapper;

  JpaDemoRepository(DemoSpringRepository demoSpringRepository, JpaMapper jpaMapper) {
    this.demoSpringRepository = demoSpringRepository;
    this.jpaMapper = jpaMapper;
  }

  @Override
  public void insert(@NonNull Demo value) {
    demoSpringRepository.save(jpaMapper.fromDomain(value));
  }

  @Override
  public List<DemoView> loadAllAsView(PageSpec page) {
    return demoSpringRepository.findAllAsView(
        PageRequest.of(page.page(), page.size(), Sort.by("id")));
  }

  @Override
  public DemoView loadAsView(@NonNull DemoId demoId) throws DemoNotFoundException {
    return demoSpringRepository.findByIdAsView(demoId.value()).stream()
        .findFirst()
        .orElseThrow(DemoNotFoundException::new);
  }

  @Override
  public Demo load(@NonNull DemoId demoId) throws DemoNotFoundException {
    return demoSpringRepository
        .findById(demoId.value())
        .map(jpaMapper::toDomain)
        .orElseThrow(DemoNotFoundException::new);
  }

  @Override
  public boolean existsByName(@NonNull DemoName name) {
    return demoSpringRepository.existsByName(name.value());
  }

  @Override
  public boolean existsByNameAndIdNot(@NonNull DemoName name, @NonNull DemoId demoId) {
    return demoSpringRepository.existsByNameAndIdNot(name.value(), demoId.value());
  }

  @Override
  public boolean existsById(@NonNull DemoId demoId) {
    return demoSpringRepository.existsById(demoId.value());
  }

  @Override
  public void delete(@NonNull DemoId demoId) {
    demoSpringRepository.deleteById(demoId.value());
  }

  @Override
  public Demo update(@NonNull Demo value) throws DemoNotFoundException {
    DemoJpa jpa =
        demoSpringRepository
            .findById(value.getId().value())
            .orElseThrow(DemoNotFoundException::new);
    jpaMapper.updateFromDomain(value, jpa);
    return jpaMapper.toDomain(demoSpringRepository.save(jpa));
  }
}
