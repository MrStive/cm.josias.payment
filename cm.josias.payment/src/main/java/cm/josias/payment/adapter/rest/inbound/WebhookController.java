package cm.josias.payment.adapter.rest.inbound;

import cm.josias.generated.payment.adapter.rest.inbound.api.WebhookApi;
import cm.josias.generated.payment.adapter.rest.inbound.dto.WebhookAckDTO;
import cm.josias.payment.application.usecase.ReceiveProviderWebhookUseCase;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Thin REST adapter for asynchronous provider webhooks (P06). No client JWT required. */
@RestController
@RequiredArgsConstructor
public class WebhookController implements WebhookApi {

  private final ReceiveProviderWebhookUseCase receiveProviderWebhookUseCase;
  private final RestMapper restMapper;

  @Override
  public ResponseEntity<WebhookAckDTO> receiveProviderWebhook(String providerCode, String body) {
    Map<String, String> headersLowercase = extractLowercaseHeaders();
    var ack = receiveProviderWebhookUseCase.execute(providerCode, headersLowercase, body);
    return ResponseEntity.ok(restMapper.toWebhookAckDto(ack));
  }

  private static Map<String, String> extractLowercaseHeaders() {
    if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
      return Map.of();
    }
    HttpServletRequest request = attrs.getRequest();
    Map<String, String> headers = new HashMap<>();
    Enumeration<String> names = request.getHeaderNames();
    while (names != null && names.hasMoreElements()) {
      String name = names.nextElement();
      headers.put(name.toLowerCase(Locale.ROOT), request.getHeader(name));
    }
    return headers;
  }
}
