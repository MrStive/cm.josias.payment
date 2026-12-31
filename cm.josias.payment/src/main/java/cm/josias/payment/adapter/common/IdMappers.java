package cm.josias.payment.adapter.common;

import cm.josias.payment.domain.request.PaymentRequestId;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface IdMappers {

  @Nullable
  default UUID toUuid(@Nullable PaymentRequestId id) {
    return (id == null) ? null : id.value();
  }

  @Nullable
  default PaymentRequestId uuidToPaymentRequestId(@Nullable UUID uuid) {
    return (uuid == null) ? null : PaymentRequestId.of(uuid);
  }
}
