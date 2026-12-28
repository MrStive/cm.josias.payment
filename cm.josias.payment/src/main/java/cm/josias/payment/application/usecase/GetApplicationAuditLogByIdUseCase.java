package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.domain.audit.AuditLogNotFoundException;
import cm.josias.payment.domain.common.ApplicationId;
import java.util.Objects;
import java.util.UUID;

/** Fetches a single immutable audit log entry scoped to the authenticated application. */
public class GetApplicationAuditLogByIdUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentAuditQueryRepository auditQueryRepository;

  public GetApplicationAuditLogByIdUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentAuditQueryRepository auditQueryRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.auditQueryRepository =
        Objects.requireNonNull(auditQueryRepository, "auditQueryRepository");
  }

  public AuditLogView execute(UUID auditId) {
    Objects.requireNonNull(auditId, "auditId must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    return auditQueryRepository
        .findByIdAndApplication(auditId, applicationId)
        .orElseThrow(AuditLogNotFoundException::new);
  }
}
