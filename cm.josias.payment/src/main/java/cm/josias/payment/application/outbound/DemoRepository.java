package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.DemoView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.demo.Demo;
import cm.josias.payment.domain.demo.DemoId;
import cm.josias.payment.domain.demo.DemoName;
import cm.josias.payment.domain.demo.DemoNotFoundException;
import java.util.List;

public interface DemoRepository {

  void insert(Demo value);

  List<DemoView> loadAllAsView(PageSpec page);

  DemoView loadAsView(DemoId demoId) throws DemoNotFoundException;

  Demo load(DemoId demoId) throws DemoNotFoundException;

  boolean existsByName(DemoName name);

  boolean existsByNameAndIdNot(DemoName name, DemoId demoId);

  boolean existsById(DemoId demoId);

  void delete(DemoId demoId);

  Demo update(Demo value) throws DemoNotFoundException;
}
