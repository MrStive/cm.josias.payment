package cm.josias.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.audit.AuditLogNotFoundException;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.MissingApplicationContextException;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuditLogUseCasesTest {

  private static final ApplicationId APP_ALPHA = ApplicationId.of("APP-ALPHA");

  @Mock private ClientApplicationContext clientApplicationContext;
  @Mock private PaymentAuditQueryRepository auditQueryRepository;

  @Test
  void shouldListAuditLogsScopedToAuthenticatedApplication() {
    AuditLogView entry = sampleEntry(UUID.randomUUID(), "APP-ALPHA");
    PageSpec page = new PageSpec(0, 20);
    given(clientApplicationContext.requireCurrentApplicationId()).willReturn(APP_ALPHA);
    given(
            auditQueryRepository.findByApplication(
                APP_ALPHA, PaymentEntityType.PAYMENT_REQUEST, "req-1", page))
        .willReturn(List.of(entry));

    ListApplicationAuditLogsUseCase useCase =
        new ListApplicationAuditLogsUseCase(clientApplicationContext, auditQueryRepository);

    List<AuditLogView> result =
        useCase.execute(
            new ListApplicationAuditLogsUseCase.Query("payment_request", " req-1 ", page));

    assertThat(result).containsExactly(entry);
  }

  @Test
  void shouldRejectMissingApplicationContext() {
    ListApplicationAuditLogsUseCase useCase =
        new ListApplicationAuditLogsUseCase(clientApplicationContext, auditQueryRepository);

    given(clientApplicationContext.requireCurrentApplicationId())
        .willThrow(new MissingApplicationContextException());
    assertThatThrownBy(
            () ->
                useCase.execute(
                    new ListApplicationAuditLogsUseCase.Query(null, null, new PageSpec(0, 10))))
        .isInstanceOf(MissingApplicationContextException.class);
  }

  @Test
  void shouldRejectInvalidEntityType() {
    ListApplicationAuditLogsUseCase useCase =
        new ListApplicationAuditLogsUseCase(clientApplicationContext, auditQueryRepository);

    given(clientApplicationContext.requireCurrentApplicationId()).willReturn(APP_ALPHA);
    assertThatThrownBy(
            () ->
                useCase.execute(
                    new ListApplicationAuditLogsUseCase.Query(
                        "UNKNOWN_TYPE", null, new PageSpec(0, 10))))
        .isInstanceOf(InvalidDomainValueException.class);
  }

  @Test
  void shouldReturnNotFoundWhenAuditLogMissingOrBelongsToAnotherApplication() {
    UUID id = UUID.randomUUID();
    given(clientApplicationContext.requireCurrentApplicationId()).willReturn(APP_ALPHA);
    given(auditQueryRepository.findByIdAndApplication(id, APP_ALPHA)).willReturn(Optional.empty());

    GetApplicationAuditLogByIdUseCase useCase =
        new GetApplicationAuditLogByIdUseCase(clientApplicationContext, auditQueryRepository);

    assertThatThrownBy(() -> useCase.execute(id)).isInstanceOf(AuditLogNotFoundException.class);
  }

  @Test
  void shouldListAdminAuditLogsWithOptionalApplicationFilter() {
    AuditLogView entry = sampleEntry(UUID.randomUUID(), "APP-BETA");
    PageSpec page = new PageSpec(0, 50);
    given(
            auditQueryRepository.findAllForAdmin(
                ApplicationId.of("APP-BETA"), PaymentEntityType.PAYMENT_REQUEST, null, page))
        .willReturn(List.of(entry));

    ListAdminAuditLogsUseCase useCase = new ListAdminAuditLogsUseCase(auditQueryRepository);

    assertThat(
            useCase.execute(
                new ListAdminAuditLogsUseCase.Query("APP-BETA", "PAYMENT_REQUEST", "  ", page)))
        .containsExactly(entry);
  }

  private static AuditLogView sampleEntry(UUID id, String appId) {
    return new AuditLogView(
        id,
        appId,
        "PAYMENT_REQUEST",
        "req-1",
        "PAYMENT_REQUEST_CREATED",
        "USER-1",
        "CLIENT_APPLICATION",
        null,
        "OPEN",
        null,
        null,
        null,
        null,
        Instant.parse("2026-12-28T10:00:00Z"));
  }
}
