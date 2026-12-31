package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.TransactionApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentTransactionDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatusHistoryDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.TransactionCancelDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.TransactionInitiateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.TransactionReceiptDTO;
import cm.josias.payment.application.usecase.CancelTransactionUseCase;
import cm.josias.payment.application.usecase.GetTransactionByIdUseCase;
import cm.josias.payment.application.usecase.GetTransactionReceiptUseCase;
import cm.josias.payment.application.usecase.InitiateElectronicPaymentUseCase;
import cm.josias.payment.application.usecase.ListTransactionStatusHistoryUseCase;
import cm.josias.payment.application.usecase.ListTransactionsUseCase;
import cm.josias.payment.application.usecase.VerifyTransactionStatusUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Thin REST adapter for electronic payment transactions and lifecycle (P02 / P04). */
@RestController
@RequiredArgsConstructor
public class TransactionController implements TransactionApi {

  private final InitiateElectronicPaymentUseCase initiateUseCase;
  private final ListTransactionsUseCase listUseCase;
  private final GetTransactionByIdUseCase getByIdUseCase;
  private final ListTransactionStatusHistoryUseCase listHistoryUseCase;
  private final GetTransactionReceiptUseCase getReceiptUseCase;
  private final CancelTransactionUseCase cancelUseCase;
  private final VerifyTransactionStatusUseCase verifyUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<PaymentTransactionDTO> initiateElectronicPayment(
      UUID requestId, String idempotencyKey, TransactionInitiateDTO dto) {
    var view = initiateUseCase.execute(restMapper.toCommand(requestId, idempotencyKey, dto));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.toTransactionDto(view));
  }

  @Override
  public ResponseEntity<List<PaymentTransactionDTO>> listTransactions(
      UUID paymentRequestId,
      String status,
      String paymentMethod,
      String providerCode,
      Integer page,
      Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<PaymentTransactionDTO> body =
        listUseCase
            .execute(
                paymentRequestId,
                status,
                paymentMethod,
                providerCode,
                pageSpec.page(),
                pageSpec.size())
            .stream()
            .map(restMapper::toTransactionDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<PaymentTransactionDTO> getTransactionById(UUID transactionId) {
    return ResponseEntity.ok(restMapper.toTransactionDto(getByIdUseCase.execute(transactionId)));
  }

  @Override
  public ResponseEntity<List<StatusHistoryDTO>> listTransactionStatusHistory(
      UUID transactionId, Integer page, Integer size) {
    PageSpec pageSpec = PageSpec.of(page, size);
    List<StatusHistoryDTO> body =
        listHistoryUseCase.execute(transactionId, pageSpec.page(), pageSpec.size()).stream()
            .map(restMapper::toStatusHistoryDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<TransactionReceiptDTO> getTransactionReceipt(UUID transactionId) {
    return ResponseEntity.ok(restMapper.toReceiptDto(getReceiptUseCase.execute(transactionId)));
  }

  @Override
  public ResponseEntity<PaymentTransactionDTO> cancelTransaction(
      UUID transactionId, String idempotencyKey, TransactionCancelDTO dto) {
    var view = cancelUseCase.execute(restMapper.toCommand(idempotencyKey, transactionId, dto));
    return ResponseEntity.ok(restMapper.toTransactionDto(view));
  }

  @Override
  public ResponseEntity<PaymentTransactionDTO> verifyTransactionStatus(UUID transactionId) {
    return ResponseEntity.ok(restMapper.toTransactionDto(verifyUseCase.execute(transactionId)));
  }
}
