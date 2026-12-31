package cm.josias.payment.adapter.rest.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import cm.josias.generated.payment.adapter.rest.inbound.dto.AuditLogDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestCreateDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.PaymentRequestDTO;
import cm.josias.generated.payment.adapter.rest.inbound.dto.StatusHistoryDTO;
import cm.josias.payment.application.usecase.CreatePaymentRequestUseCase;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.PaymentRequestView;
import cm.josias.payment.application.views.StatusHistoryView;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class RestMapperTest {

  private final RestMapper mapper = Mappers.getMapper(RestMapper.class);

  @Test
  void shouldMapCreatePaymentRequestDtoToCommand() {
    PaymentRequestCreateDTO dto =
        new PaymentRequestCreateDTO()
            .amount(new BigDecimal("10000"))
            .currency("XAF")
            .payerReference("USER-1")
            .externalReference("EXT-1")
            .expiresAt("2027-01-01T10:00:00Z");

    CreatePaymentRequestUseCase.Command command = mapper.toCommand("idem-1", dto);

    assertThat(command.idempotencyKey()).isEqualTo("idem-1");
    assertThat(command.amount()).isEqualByComparingTo("10000");
    assertThat(command.currency()).isEqualTo("XAF");
    assertThat(command.expiresAt()).isEqualTo("2027-01-01T10:00:00Z");
  }

  @Test
  void shouldMapPaymentRequestViewAndStatusHistoryViewToDtos() {
    UUID id = UUID.randomUUID();
    Instant now = Instant.parse("2026-12-31T10:15:30Z");
    PaymentRequestView view =
        new PaymentRequestView(
            id,
            "APP-ALPHA",
            new BigDecimal("25000"),
            "XAF",
            "USER-1",
            "EXT-1",
            "SRC-A",
            "desc",
            "ORANGE_MONEY",
            "https://app.example/return",
            "MERCHANT",
            null,
            "OPEN",
            now.plusSeconds(3600),
            null,
            null,
            null,
            now,
            now,
            List.of());

    PaymentRequestDTO dto = mapper.toPaymentRequestDto(view);
    assertThat(dto.getId()).isEqualTo(id);
    assertThat(dto.getApplicationId()).isEqualTo("APP-ALPHA");
    assertThat(dto.getStatus()).isEqualTo("OPEN");
    assertThat(dto.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 31, 10, 15, 30));

    StatusHistoryView historyView =
        new StatusHistoryView(
            UUID.randomUUID(),
            "APP-ALPHA",
            "PAYMENT_REQUEST",
            id.toString(),
            null,
            "OPEN",
            "CLIENT_API",
            null,
            "created",
            "USER-1",
            now);
    StatusHistoryDTO historyDto = mapper.toStatusHistoryDto(historyView);
    assertThat(historyDto.getNewStatus()).isEqualTo("OPEN");
    assertThat(historyDto.getChangedAt()).isEqualTo(LocalDateTime.of(2026, 12, 31, 10, 15, 30));
  }

  @Test
  void shouldMapAuditLogViewToDtoWithUtcTimestamp() {
    UUID id = UUID.randomUUID();
    AuditLogView view =
        new AuditLogView(
            id,
            "APP-ALPHA",
            "PAYMENT_REQUEST",
            "req-1",
            "PAYMENT_REQUEST_CREATED",
            "USER-1",
            "CLIENT_APPLICATION",
            null,
            "OPEN",
            "initial",
            "FLW-123",
            "corr-1",
            "{}",
            Instant.parse("2026-12-28T10:15:30Z"));

    AuditLogDTO dto = mapper.toAuditLogDto(view);

    assertThat(dto.getId()).isEqualTo(id);
    assertThat(dto.getApplicationId()).isEqualTo("APP-ALPHA");
    assertThat(dto.getEntityType()).isEqualTo("PAYMENT_REQUEST");
    assertThat(dto.getOccurredAt()).isEqualTo(LocalDateTime.of(2026, 12, 28, 10, 15, 30));
  }
}
