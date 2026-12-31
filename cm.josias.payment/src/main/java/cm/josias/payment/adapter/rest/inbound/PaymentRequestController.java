package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.PaymentRequestApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestCancelDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestExpirationBatchDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatusHistoryDTO;
import cm.josias.payment.application.usecase.CancelPaymentRequestUseCase;
import cm.josias.payment.application.usecase.CreatePaymentRequestUseCase;
import cm.josias.payment.application.usecase.ExpireOverduePaymentRequestsUseCase;
import cm.josias.payment.application.usecase.GetPaymentRequestByIdUseCase;
import cm.josias.payment.application.usecase.ListPaymentRequestStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListPaymentRequestsUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Thin REST adapter for payment requests (P01). */
@RestController
@RequiredArgsConstructor
public class PaymentRequestController implements PaymentRequestApi {

  private final CreatePaymentRequestUseCase createUseCase;
  private final ListPaymentRequestsUseCase listUseCase;
  private final GetPaymentRequestByIdUseCase getByIdUseCase;
  private final ListPaymentRequestStatusHistoryUseCase listHistoryUseCase;
  private final CancelPaymentRequestUseCase cancelUseCase;
  private final ExpireOverduePaymentRequestsUseCase expireUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<PaymentRequestDTO> createPaymentRequest(
      String idempotencyKey, PaymentRequestCreateDTO dto) {
    var view = createUseCase.execute(restMapper.toCommand(idempotencyKey, dto));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.toPaymentRequestDto(view));
  }

  @Override
  public ResponseEntity<List<PaymentRequestDTO>> listPaymentRequests(
      String status, String externalReference, String payerReference, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<PaymentRequestDTO> body =
        listUseCase
            .execute(status, externalReference, payerReference, pageSpec.page(), pageSpec.size())
            .stream()
            .map(restMapper::toPaymentRequestDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<PaymentRequestDTO> getPaymentRequestById(UUID requestId) {
    return ResponseEntity.ok(restMapper.toPaymentRequestDto(getByIdUseCase.execute(requestId)));
  }

  @Override
  public ResponseEntity<List<StatusHistoryDTO>> listPaymentRequestStatusHistory(
      UUID requestId, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<StatusHistoryDTO> body =
        listHistoryUseCase.execute(requestId, pageSpec.page(), pageSpec.size()).stream()
            .map(restMapper::toStatusHistoryDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<PaymentRequestDTO> cancelPaymentRequest(
      UUID requestId, String idempotencyKey, PaymentRequestCancelDTO dto) {
    var view = cancelUseCase.execute(restMapper.toCommand(idempotencyKey, requestId, dto));
    return ResponseEntity.ok(restMapper.toPaymentRequestDto(view));
  }

  @Override
  public ResponseEntity<PaymentRequestExpirationBatchDTO> expireOverduePaymentRequests() {
    int expired = expireUseCase.execute();
    return ResponseEntity.ok(new PaymentRequestExpirationBatchDTO().expiredCount(expired));
  }
}
