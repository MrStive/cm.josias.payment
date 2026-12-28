package cm.josias.payment.application.outbound;

import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Read-only query port for immutable audit logs with strict application isolation. */
public interface PaymentAuditQueryRepository {

  List<AuditLogView> findByApplication(
      ApplicationId applicationId,
      @Nullable PaymentEntityType entityType,
      @Nullable String entityId,
      PageSpec page);

  Optional<AuditLogView> findByIdAndApplication(UUID auditId, ApplicationId applicationId);

  List<AuditLogView> findAllForAdmin(
      @Nullable ApplicationId applicationId,
      @Nullable PaymentEntityType entityType,
      @Nullable String entityId,
      PageSpec page);
}
