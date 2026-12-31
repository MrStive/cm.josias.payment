package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.RefundApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ElectronicRefundCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualRefundCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentEvidenceDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.RefundConfirmDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.RefundDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.RefundFailDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatusHistoryDTO;
import cm.josias.payment.application.usecase.ConfirmRefundUseCase;
import cm.josias.payment.application.usecase.FailRefundUseCase;
import cm.josias.payment.application.usecase.GetRefundByIdUseCase;
import cm.josias.payment.application.usecase.InitiateElectronicRefundUseCase;
import cm.josias.payment.application.usecase.ListRefundEvidencesUseCase;
import cm.josias.payment.application.usecase.ListRefundStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListRefundsUseCase;
import cm.josias.payment.application.usecase.RecordManualRefundUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Thin REST adapter for electronic and manual refunds (P07). */
@RestController
@RequiredArgsConstructor
public class RefundController implements RefundApi {

  private final InitiateElectronicRefundUseCase initiateElectronicUseCase;
  private final RecordManualRefundUseCase recordManualUseCase;
  private final ListRefundsUseCase listUseCase;
  private final GetRefundByIdUseCase getByIdUseCase;
  private final ConfirmRefundUseCase confirmUseCase;
  private final FailRefundUseCase failUseCase;
  private final ListRefundStatusHistoryUseCase listHistoryUseCase;
  private final ListRefundEvidencesUseCase listEvidencesUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<RefundDTO> initiateElectronicRefund(
      String idempotencyKey, ElectronicRefundCreateDTO dto) {
    var view = initiateElectronicUseCase.execute(restMapper.toCommand(idempotencyKey, dto));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.toRefundDto(view));
  }

  @Override
  public ResponseEntity<RefundDTO> recordManualRefund(
      String idempotencyKey, ManualRefundCreateDTO dto) {
    var view = recordManualUseCase.execute(restMapper.toCommand(idempotencyKey, dto));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.toRefundDto(view));
  }

  @Override
  public ResponseEntity<List<RefundDTO>> listRefunds(
      UUID originalPaymentId, String status, String executionMode, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    return ResponseEntity.ok(
        listUseCase
            .execute(originalPaymentId, status, executionMode, pageSpec.page(), pageSpec.size())
            .stream()
            .map(restMapper::toRefundDto)
            .toList());
  }

  @Override
  public ResponseEntity<RefundDTO> getRefundById(UUID refundId) {
    return ResponseEntity.ok(restMapper.toRefundDto(getByIdUseCase.execute(refundId)));
  }

  @Override
  public ResponseEntity<RefundDTO> confirmRefund(
      UUID refundId, String idempotencyKey, RefundConfirmDTO dto) {
    var safeDto = dto == null ? new RefundConfirmDTO() : dto;
    var view = confirmUseCase.execute(restMapper.toCommand(idempotencyKey, refundId, safeDto));
    return ResponseEntity.ok(restMapper.toRefundDto(view));
  }

  @Override
  public ResponseEntity<RefundDTO> failRefund(
      UUID refundId, String idempotencyKey, RefundFailDTO dto) {
    var view = failUseCase.execute(restMapper.toCommand(idempotencyKey, refundId, dto));
    return ResponseEntity.ok(restMapper.toRefundDto(view));
  }

  @Override
  public ResponseEntity<List<StatusHistoryDTO>> listRefundStatusHistory(
      UUID refundId, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    return ResponseEntity.ok(
        listHistoryUseCase.execute(refundId, pageSpec.page(), pageSpec.size()).stream()
            .map(restMapper::toStatusHistoryDto)
            .toList());
  }

  @Override
  public ResponseEntity<List<PaymentEvidenceDTO>> listRefundEvidences(UUID refundId) {
    return ResponseEntity.ok(
        listEvidencesUseCase.execute(refundId).stream().map(restMapper::toEvidenceDto).toList());
  }
}
