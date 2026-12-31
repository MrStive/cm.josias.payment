package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.ReconciliationApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.AnomalyResolutionRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PendingVerificationSummaryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ReconciliationAnomalyDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ReconciliationRunRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ReconciliationRunSummaryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatementImportRequestDTO;
import cm.josias.payment.application.usecase.GetReconciliationAnomalyByIdUseCase;
import cm.josias.payment.application.usecase.ListReconciliationAnomaliesUseCase;
import cm.josias.payment.application.usecase.ReconcileProviderTransactionsUseCase;
import cm.josias.payment.application.usecase.ResolveReconciliationAnomalyUseCase;
import cm.josias.payment.application.usecase.VerifyPendingTransactionsBatchUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Thin admin REST adapter for transaction verification and reconciliation (P08). */
@RestController
@RequiredArgsConstructor
public class ReconciliationController implements ReconciliationApi {

  private final ReconcileProviderTransactionsUseCase reconcileUseCase;
  private final VerifyPendingTransactionsBatchUseCase verifyPendingUseCase;
  private final ListReconciliationAnomaliesUseCase listAnomaliesUseCase;
  private final GetReconciliationAnomalyByIdUseCase getAnomalyByIdUseCase;
  private final ResolveReconciliationAnomalyUseCase resolveAnomalyUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<ReconciliationRunSummaryDTO> runProviderReconciliation(
      ReconciliationRunRequestDTO dto) {
    var summary = reconcileUseCase.runFromProviderApi(restMapper.toRunApiCommand(dto));
    return ResponseEntity.ok(restMapper.toRunSummaryDto(summary));
  }

  @Override
  public ResponseEntity<ReconciliationRunSummaryDTO> importReconciliationStatement(
      StatementImportRequestDTO dto) {
    var summary = reconcileUseCase.runFromStatementImport(restMapper.toImportCommand(dto));
    return ResponseEntity.ok(restMapper.toRunSummaryDto(summary));
  }

  @Override
  public ResponseEntity<PendingVerificationSummaryDTO> verifyPendingTransactions(Integer limit) {
    int effectiveLimit = limit == null ? 50 : limit;
    return ResponseEntity.ok(
        restMapper.toPendingSummaryDto(verifyPendingUseCase.execute(effectiveLimit)));
  }

  @Override
  public ResponseEntity<List<ReconciliationAnomalyDTO>> listReconciliationAnomalies(
      String providerCode,
      String anomalyType,
      String resolutionStatus,
      Integer page,
      Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    return ResponseEntity.ok(
        listAnomaliesUseCase
            .execute(providerCode, anomalyType, resolutionStatus, pageSpec.page(), pageSpec.size())
            .stream()
            .map(restMapper::toAnomalyDto)
            .toList());
  }

  @Override
  public ResponseEntity<ReconciliationAnomalyDTO> getReconciliationAnomalyById(UUID anomalyId) {
    return ResponseEntity.ok(restMapper.toAnomalyDto(getAnomalyByIdUseCase.execute(anomalyId)));
  }

  @Override
  public ResponseEntity<ReconciliationAnomalyDTO> resolveReconciliationAnomaly(
      UUID anomalyId, AnomalyResolutionRequestDTO dto) {
    var view = resolveAnomalyUseCase.execute(restMapper.toCommand(anomalyId, dto));
    return ResponseEntity.ok(restMapper.toAnomalyDto(view));
  }
}
