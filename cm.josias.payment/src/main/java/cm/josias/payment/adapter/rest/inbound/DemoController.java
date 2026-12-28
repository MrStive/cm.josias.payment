package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.DemoApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.DemoUpdateDTO;
import cm.josias.payment.application.usecase.CreateDemoUseCase;
import cm.josias.payment.application.usecase.DeleteDemoUseCase;
import cm.josias.payment.application.usecase.GetAllDemoUseCase;
import cm.josias.payment.application.usecase.GetDemoByIdUseCase;
import cm.josias.payment.application.usecase.UpdateDemoUseCase;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DemoController implements DemoApi {

  private final RestMapper restMapper;
  private final CreateDemoUseCase createDemoUseCase;
  private final GetAllDemoUseCase getAllDemoUseCase;
  private final GetDemoByIdUseCase getDemoByIdUseCase;
  private final UpdateDemoUseCase updateDemoUseCase;
  private final DeleteDemoUseCase deleteDemoUseCase;

  public DemoController(
      RestMapper restMapper,
      CreateDemoUseCase createDemoUseCase,
      GetAllDemoUseCase getAllDemoUseCase,
      GetDemoByIdUseCase getDemoByIdUseCase,
      UpdateDemoUseCase updateDemoUseCase,
      DeleteDemoUseCase deleteDemoUseCase) {
    this.restMapper = restMapper;
    this.createDemoUseCase = createDemoUseCase;
    this.getAllDemoUseCase = getAllDemoUseCase;
    this.getDemoByIdUseCase = getDemoByIdUseCase;
    this.updateDemoUseCase = updateDemoUseCase;
    this.deleteDemoUseCase = deleteDemoUseCase;
  }

  @Override
  public ResponseEntity<List<DemoDTO>> fetchAllDemo(Integer page, Integer size) {
    var result =
        getAllDemoUseCase.execute(new GetAllDemoUseCase.Query(page, size)).stream()
            .map(restMapper::fromDomain)
            .toList();
    return ResponseEntity.ok(result);
  }

  @Override
  public ResponseEntity<DemoDTO> fetchDemoById(UUID demoId) {
    var view = getDemoByIdUseCase.execute(new GetDemoByIdUseCase.Query(demoId));
    return ResponseEntity.ok(restMapper.fromDomain(view));
  }

  @Override
  public ResponseEntity<DemoDTO> createDemo(DemoCreateDTO demoCreateDTO) {
    var created = createDemoUseCase.execute(restMapper.toCommand(demoCreateDTO));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.fromDomain(created));
  }

  @Override
  public ResponseEntity<DemoDTO> updateDemo(UUID demoId, DemoUpdateDTO demoUpdateDTO) {
    var updated = updateDemoUseCase.execute(restMapper.toCommand(demoId, demoUpdateDTO));
    return ResponseEntity.ok(restMapper.fromDomain(updated));
  }

  @Override
  public ResponseEntity<Void> deleteDemo(UUID demoId) {
    deleteDemoUseCase.execute(new DeleteDemoUseCase.Command(demoId));
    return ResponseEntity.noContent().build();
  }
}
