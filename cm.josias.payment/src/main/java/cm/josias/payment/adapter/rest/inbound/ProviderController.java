package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.ProviderApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderActivationDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentProviderUpdateDTO;
import cm.josias.payment.application.usecase.ChangePaymentProviderActivationUseCase;
import cm.josias.payment.application.usecase.GetPaymentProviderByIdUseCase;
import cm.josias.payment.application.usecase.ListPaymentProvidersUseCase;
import cm.josias.payment.application.usecase.RegisterPaymentProviderUseCase;
import cm.josias.payment.application.usecase.UpdatePaymentProviderUseCase;
import cm.josias.payment.application.views.PageSpec;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Technical administration REST controller for payment providers (P03). */
@RestController
@RequiredArgsConstructor
public class ProviderController implements ProviderApi {

  private final RegisterPaymentProviderUseCase registerUseCase;
  private final UpdatePaymentProviderUseCase updateUseCase;
  private final ChangePaymentProviderActivationUseCase activationUseCase;
  private final GetPaymentProviderByIdUseCase getByIdUseCase;
  private final ListPaymentProvidersUseCase listUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<PaymentProviderDTO> registerPaymentProvider(
      String idempotencyKey, PaymentProviderCreateDTO dto) {
    var view = registerUseCase.execute(restMapper.toCommand(idempotencyKey, dto));
    return ResponseEntity.status(HttpStatus.CREATED).body(restMapper.toProviderDto(view));
  }

  @Override
  public ResponseEntity<List<PaymentProviderDTO>> listPaymentProviders(
      String environment, Boolean active, Integer page, Integer size) {
    List<PaymentProviderDTO> body =
        listUseCase
            .execute(
                new ListPaymentProvidersUseCase.Query(environment, active, PageSpec.of(page, size)))
            .stream()
            .map(restMapper::toProviderDto)
            .toList();
    return ResponseEntity.ok(body);
  }

  @Override
  public ResponseEntity<PaymentProviderDTO> getPaymentProviderById(UUID providerId) {
    return ResponseEntity.ok(restMapper.toProviderDto(getByIdUseCase.execute(providerId)));
  }

  @Override
  public ResponseEntity<PaymentProviderDTO> updatePaymentProvider(
      UUID providerId, PaymentProviderUpdateDTO dto) {
    return ResponseEntity.ok(
        restMapper.toProviderDto(updateUseCase.execute(restMapper.toCommand(providerId, dto))));
  }

  @Override
  public ResponseEntity<PaymentProviderDTO> changePaymentProviderActivation(
      UUID providerId, PaymentProviderActivationDTO dto) {
    return ResponseEntity.ok(
        restMapper.toProviderDto(
            activationUseCase.execute(
                new ChangePaymentProviderActivationUseCase.Command(
                    providerId, Boolean.TRUE.equals(dto.getActive()), dto.getReason()))));
  }
}
