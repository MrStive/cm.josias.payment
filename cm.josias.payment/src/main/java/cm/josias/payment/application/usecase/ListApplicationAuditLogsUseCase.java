package cm.josias.payment.application.usecase;

import cm.josias.payment.application.outbound.ClientApplicationContext;
import cm.josias.payment.application.outbound.PaymentAuditQueryRepository;
import cm.josias.payment.application.views.AuditLogView;
import cm.josias.payment.application.views.PageSpec;
import cm.josias.payment.domain.common.ApplicationId;
import cm.josias.payment.domain.common.InvalidDomainValueException;
import cm.josias.payment.domain.common.PaymentEntityType;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Lists immutable audit log entries strictly isolated to the authenticated application. */
public class ListApplicationAuditLogsUseCase {

  private final ClientApplicationContext clientApplicationContext;
  private final PaymentAuditQueryRepository auditQueryRepository;

  public ListApplicationAuditLogsUseCase(
      ClientApplicationContext clientApplicationContext,
      PaymentAuditQueryRepository auditQueryRepository) {
    this.clientApplicationContext =
        Objects.requireNonNull(clientApplicationContext, "clientApplicationContext");
    this.auditQueryRepository =
        Objects.requireNonNull(auditQueryRepository, "auditQueryRepository");
  }

  public List<AuditLogView> execute(Query query) {
    Objects.requireNonNull(query, "query must not be null");
    ApplicationId applicationId = clientApplicationContext.requireCurrentApplicationId();
    PaymentEntityType entityType = parseEntityType(query.entityType());
    String entityId = normalizeOptional(query.entityId());
    return auditQueryRepository.findByApplication(
        applicationId, entityType, entityId, query.page());
  }

  @Nullable
  static PaymentEntityType parseEntityType(@Nullable String rawEntityType) {
    String normalized = normalizeOptional(rawEntityType);
    if (normalized == null) {
      return null;
    }
    try {
      return PaymentEntityType.valueOf(normalized.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      throw new InvalidDomainValueException("unknown entityType: " + normalized);
    }
  }

  @Nullable
  static String normalizeOptional(@Nullable String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  public record Query(@Nullable String entityType, @Nullable String entityId, PageSpec page) {}
}
