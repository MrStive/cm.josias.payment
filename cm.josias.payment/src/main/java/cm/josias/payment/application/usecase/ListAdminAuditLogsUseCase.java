package cm.josias.payment.application.usecase;

import static cm.josias.payment.application.usecase.ListApplicationAuditLogsUseCase.normalizeOptional;
import static cm.josias.payment.application.usecase.ListApplicationAuditLogsUseCase.parseEntityType;

import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Lists immutable audit log entries across applications for authorized technical admins. */
public class ListAdminAuditLogsUseCase {

  private final PaymentAuditQueryRepository auditQueryRepository;

  public ListAdminAuditLogsUseCase(PaymentAuditQueryRepository auditQueryRepository) {
    this.auditQueryRepository =
        Objects.requireNonNull(auditQueryRepository, "auditQueryRepository");
  }

  public List<AuditLogView> execute(Query query) {
    Objects.requireNonNull(query, "query must not be null");
    String rawAppId = normalizeOptional(query.applicationId());
    ApplicationId applicationId = rawAppId == null ? null : ApplicationId.of(rawAppId);
    PaymentEntityType entityType = parseEntityType(query.entityType());
    String entityId = normalizeOptional(query.entityId());
    return auditQueryRepository.findAllForAdmin(applicationId, entityType, entityId, query.page());
  }

  public record Query(
      @Nullable String applicationId,
      @Nullable String entityType,
      @Nullable String entityId,
      PageSpec page) {}
}
