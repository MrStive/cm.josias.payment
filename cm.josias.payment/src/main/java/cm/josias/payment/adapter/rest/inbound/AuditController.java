package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.AuditApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.AuditLogDTO;
import cm.josias.payment.application.usecase.GetApplicationAuditLogByIdUseCase;
import cm.josias.payment.application.usecase.ListAdminAuditLogsUseCase;
import cm.josias.payment.application.usecase.ListApplicationAuditLogsUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Read-only REST controller exposing immutable audit logs (P09). */
@RestController
@RequiredArgsConstructor
public class AuditController implements AuditApi {

  private final ListApplicationAuditLogsUseCase listApplicationAuditLogsUseCase;
  private final GetApplicationAuditLogByIdUseCase getApplicationAuditLogByIdUseCase;
  private final ListAdminAuditLogsUseCase listAdminAuditLogsUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<List<AuditLogDTO>> listApplicationAuditLogs(
      String entityType, String entityId, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<AuditLogDTO> body =
        listApplicationAuditLogsUseCase
            .execute(new ListApplicationAuditLogsUseCase.Query(entityType, entityId, pageSpec))
            .stream()
            .map(restMapper::toAuditLogDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<AuditLogDTO> getApplicationAuditLogById(UUID auditId) {
    return ResponseEntity.ok(
        restMapper.toAuditLogDto(getApplicationAuditLogByIdUseCase.execute(auditId)));
  }

  @Override
  public ResponseEntity<List<AuditLogDTO>> listAdminAuditLogs(
      String applicationId, String entityType, String entityId, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<AuditLogDTO> body =
        listAdminAuditLogsUseCase
            .execute(
                new ListAdminAuditLogsUseCase.Query(applicationId, entityType, entityId, pageSpec))
            .stream()
            .map(restMapper::toAuditLogDto)
            .toList();
    return ResponseEntity.ok(body);
  }
}
