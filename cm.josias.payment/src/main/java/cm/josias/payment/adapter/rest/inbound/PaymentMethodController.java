package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.PaymentMethodApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.AvailablePaymentMethodDTO;
import cm.josias.payment.application.usecase.ListAvailablePaymentMethodsUseCase;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Client-facing REST controller listing active, operational payment methods (P03). */
@RestController
@RequiredArgsConstructor
public class PaymentMethodController implements PaymentMethodApi {

  private final ListAvailablePaymentMethodsUseCase listAvailablePaymentMethodsUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<List<AvailablePaymentMethodDTO>> listAvailablePaymentMethods(
      String currency) {
    List<AvailablePaymentMethodDTO> body =
        listAvailablePaymentMethodsUseCase.execute(currency).stream()
            .map(restMapper::toAvailablePaymentMethodDto)
            .toList();
    return ResponseEntity.ok(body);
  }
}
