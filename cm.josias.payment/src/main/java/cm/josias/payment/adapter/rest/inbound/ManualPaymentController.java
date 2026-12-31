package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.ManualPaymentApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCancelDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCorrectionDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCorrectionRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentReceiptDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentRejectionDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.ManualPaymentValidationDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentEvidenceCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentEvidenceDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatusHistoryDTO;
import cm.josias.payment.application.usecase.AttachManualPaymentEvidenceUseCase;
import cm.josias.payment.application.usecase.CancelManualPaymentUseCase;
import cm.josias.payment.application.usecase.CorrectManualPaymentUseCase;
import cm.josias.payment.application.usecase.GetManualPaymentByIdUseCase;
import cm.josias.payment.application.usecase.GetManualPaymentReceiptUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentCorrectionsUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentEvidencesUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListManualPaymentsUseCase;
import cm.josias.payment.application.usecase.RecordManualPaymentUseCase;
import cm.josias.payment.application.usecase.RejectManualPaymentUseCase;
import cm.josias.payment.application.usecase.ValidateManualPaymentUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Thin REST adapter for manual/external payments (P05). */
@RestController
@RequiredArgsConstructor
public class ManualPaymentController implements ManualPaymentApi {

  private final RecordManualPaymentUseCase recordUseCase;
  private final ListManualPaymentsUseCase listUseCase;
  private final GetManualPaymentByIdUseCase getByIdUseCase;
  private final ValidateManualPaymentUseCase validateUseCase;
  private final RejectManualPaymentUseCase rejectUseCase;
  private final CorrectManualPaymentUseCase correctUseCase;
  private final CancelManualPaymentUseCase cancelUseCase;
  private final AttachManualPaymentEvidenceUseCase attachEvidenceUseCase;
  private final ListManualPaymentEvidencesUseCase listEvidencesUseCase;
  private final ListManualPaymentCorrectionsUseCase listCorrectionsUseCase;
  private final ListManualPaymentStatusHistoryUseCase listHistoryUseCase;
  private final GetManualPaymentReceiptUseCase getReceiptUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<ManualPaymentDTO> recordManualPayment(
      String idempotencyKey, ManualPaymentCreateDTO dto) {
    var view = recordUseCase.execute(restMapper.toCommand(idempotencyKey, dto));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.toManualPaymentDto(view));
  }

  @Override
  public ResponseEntity<List<ManualPaymentDTO>> listManualPayments(
      String status,
      String paymentMethod,
      String externalReference,
      String payerReference,
      Integer page,
      Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<ManualPaymentDTO> body =
        listUseCase
            .execute(
                status,
                paymentMethod,
                externalReference,
                payerReference,
                pageSpec.page(),
                pageSpec.size())
            .stream()
            .map(restMapper::toManualPaymentDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<ManualPaymentDTO> getManualPaymentById(UUID manualPaymentId) {
    return ResponseEntity.ok(
        restMapper.toManualPaymentDto(getByIdUseCase.execute(manualPaymentId)));
  }

  @Override
  public ResponseEntity<ManualPaymentDTO> validateManualPayment(
      UUID manualPaymentId, String idempotencyKey, ManualPaymentValidationDTO dto) {
    var view = validateUseCase.execute(restMapper.toCommand(idempotencyKey, manualPaymentId, dto));
    return ResponseEntity.ok(restMapper.toManualPaymentDto(view));
  }

  @Override
  public ResponseEntity<ManualPaymentDTO> rejectManualPayment(
      UUID manualPaymentId, String idempotencyKey, ManualPaymentRejectionDTO dto) {
    var view = rejectUseCase.execute(restMapper.toCommand(idempotencyKey, manualPaymentId, dto));
    return ResponseEntity.ok(restMapper.toManualPaymentDto(view));
  }

  @Override
  public ResponseEntity<ManualPaymentDTO> correctManualPayment(
      UUID manualPaymentId, String idempotencyKey, ManualPaymentCorrectionRequestDTO dto) {
    var view = correctUseCase.execute(restMapper.toCommand(idempotencyKey, manualPaymentId, dto));
    return ResponseEntity.ok(restMapper.toManualPaymentDto(view));
  }

  @Override
  public ResponseEntity<ManualPaymentDTO> cancelManualPayment(
      UUID manualPaymentId, String idempotencyKey, ManualPaymentCancelDTO dto) {
    var view = cancelUseCase.execute(restMapper.toCommand(idempotencyKey, manualPaymentId, dto));
    return ResponseEntity.ok(restMapper.toManualPaymentDto(view));
  }

  @Override
  public ResponseEntity<PaymentEvidenceDTO> attachManualPaymentEvidence(
      UUID manualPaymentId, PaymentEvidenceCreateDTO dto) {
    var view = attachEvidenceUseCase.execute(restMapper.toCommand(manualPaymentId, dto));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.toEvidenceDto(view));
  }

  @Override
  public ResponseEntity<List<PaymentEvidenceDTO>> listManualPaymentEvidences(UUID manualPaymentId) {
    return ResponseEntity.ok(
        listEvidencesUseCase.execute(manualPaymentId).stream()
            .map(restMapper::toEvidenceDto)
            .toList());
  }

  @Override
  public ResponseEntity<List<ManualPaymentCorrectionDTO>> listManualPaymentCorrections(
      UUID manualPaymentId) {
    return ResponseEntity.ok(
        listCorrectionsUseCase.execute(manualPaymentId).stream()
            .map(restMapper::toCorrectionDto)
            .toList());
  }

  @Override
  public ResponseEntity<List<StatusHistoryDTO>> listManualPaymentStatusHistory(
      UUID manualPaymentId, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    return ResponseEntity.ok(
        listHistoryUseCase.execute(manualPaymentId, pageSpec.page(), pageSpec.size()).stream()
            .map(restMapper::toStatusHistoryDto)
            .toList());
  }

  @Override
  public ResponseEntity<ManualPaymentReceiptDTO> getManualPaymentReceipt(UUID manualPaymentId) {
    return ResponseEntity.ok(
        restMapper.toManualPaymentReceiptDto(getReceiptUseCase.execute(manualPaymentId)));
  }
}
