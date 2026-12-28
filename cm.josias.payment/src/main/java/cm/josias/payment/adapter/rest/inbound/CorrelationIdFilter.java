package cm.josias.payment.adapter.rest.inbound;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Propagates a correlation identifier across the request, logs, error responses, and outbox events.
 * A caller-provided {@code X-Correlation-Id} is preserved when it is a valid UUID; otherwise a new
 * identifier is generated.
 */
@Component
public class CorrelationIdFilter extends OncePerRequestFilter {

  public static final String HEADER = "X-Correlation-Id";
  public static final String MDC_KEY = "correlationId";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    UUID correlationId =
        Optional.ofNullable(request.getHeader(HEADER))
            .flatMap(CorrelationIdFilter::parse)
            .orElseGet(UUID::randomUUID);
    MDC.put(MDC_KEY, correlationId.toString());
    response.setHeader(HEADER, correlationId.toString());
    try {
      filterChain.doFilter(request, response);
    } finally {
      MDC.remove(MDC_KEY);
    }
  }

  private static Optional<UUID> parse(String value) {
    try {
      return Optional.of(UUID.fromString(value));
    } catch (IllegalArgumentException exception) {
      return Optional.empty();
    }
  }
}
