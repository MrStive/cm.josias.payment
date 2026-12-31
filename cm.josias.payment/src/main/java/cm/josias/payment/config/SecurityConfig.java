package cm.josias.payment.config;

import static cm.josias.payment.domain.Constants.PATH_ADMIN_AUDIT_LOGS;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_NOTIFICATIONS;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_NOTIFICATION_ID;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_NOTIFICATION_REPLAY;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_PAYMENT_REQUESTS_EXPIRE;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_PROVIDERS;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_PROVIDER_ACTIVATION;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_PROVIDER_ID;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_RECONCILIATION_ANOMALIES;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_RECONCILIATION_ANOMALY_ID;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_RECONCILIATION_ANOMALY_RESOLVE;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_RECONCILIATION_IMPORT;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_RECONCILIATION_RUN;
import static cm.josias.payment.domain.Constants.PATH_ADMIN_RECONCILIATION_VERIFY_PENDING;
import static cm.josias.payment.domain.Constants.PATH_AUDIT_LOGS;
import static cm.josias.payment.domain.Constants.PATH_AUDIT_LOG_ID;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENTS;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_CANCEL;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_CORRECT;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_CORRECTIONS;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_EVIDENCES;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_HISTORY;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_ID;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_RECEIPT;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_REJECT;
import static cm.josias.payment.domain.Constants.PATH_MANUAL_PAYMENT_VALIDATE;
import static cm.josias.payment.domain.Constants.PATH_PAYMENT_METHODS;
import static cm.josias.payment.domain.Constants.PATH_PAYMENT_REQUESTS;
import static cm.josias.payment.domain.Constants.PATH_PAYMENT_REQUEST_CANCEL;
import static cm.josias.payment.domain.Constants.PATH_PAYMENT_REQUEST_HISTORY;
import static cm.josias.payment.domain.Constants.PATH_PAYMENT_REQUEST_ID;
import static cm.josias.payment.domain.Constants.PATH_PAYMENT_REQUEST_TRANSACTIONS;
import static cm.josias.payment.domain.Constants.PATH_REFUNDS;
import static cm.josias.payment.domain.Constants.PATH_REFUNDS_ELECTRONIC;
import static cm.josias.payment.domain.Constants.PATH_REFUNDS_MANUAL;
import static cm.josias.payment.domain.Constants.PATH_REFUND_CONFIRM;
import static cm.josias.payment.domain.Constants.PATH_REFUND_EVIDENCES;
import static cm.josias.payment.domain.Constants.PATH_REFUND_FAIL;
import static cm.josias.payment.domain.Constants.PATH_REFUND_HISTORY;
import static cm.josias.payment.domain.Constants.PATH_REFUND_ID;
import static cm.josias.payment.domain.Constants.PATH_TRANSACTIONS;
import static cm.josias.payment.domain.Constants.PATH_TRANSACTION_CANCEL;
import static cm.josias.payment.domain.Constants.PATH_TRANSACTION_HISTORY;
import static cm.josias.payment.domain.Constants.PATH_TRANSACTION_ID;
import static cm.josias.payment.domain.Constants.PATH_TRANSACTION_RECEIPT;
import static cm.josias.payment.domain.Constants.PATH_TRANSACTION_VERIFY;
import static cm.josias.payment.domain.Constants.PATH_WEBHOOK_PROVIDER;
import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

  @Order(0)
  @Bean
  public SecurityFilterChain healthEndpoints(HttpSecurity http) throws Exception {
    return http.securityMatcher("/actuator/health", "/actuator/health/**", "/actuator/info")
        .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
        .build();
  }

  @SuppressWarnings("java:S4502")
  @Order(1)
  @Bean
  public SecurityFilterChain webhookEndpoints(HttpSecurity http) throws Exception {
    return http.securityMatcher(PATH_WEBHOOK_PROVIDER)
        .csrf(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(HttpMethod.POST, PATH_WEBHOOK_PROVIDER)
                    .permitAll()
                    .anyRequest()
                    .denyAll())
        .sessionManagement(session -> session.sessionCreationPolicy(STATELESS))
        .build();
  }

  @SuppressWarnings("java:S4502")
  @Order(2)
  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(
            authorize ->
                authorize
                    .requestMatchers(HttpMethod.POST, PATH_PAYMENT_REQUESTS)
                    .hasAuthority(Scopes.PAYMENT_REQUEST_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_PAYMENT_REQUESTS)
                    .hasAuthority(Scopes.PAYMENT_REQUEST_READ)
                    .requestMatchers(HttpMethod.GET, PATH_PAYMENT_REQUEST_ID)
                    .hasAuthority(Scopes.PAYMENT_REQUEST_READ)
                    .requestMatchers(HttpMethod.GET, PATH_PAYMENT_REQUEST_HISTORY)
                    .hasAuthority(Scopes.PAYMENT_REQUEST_READ)
                    .requestMatchers(HttpMethod.POST, PATH_PAYMENT_REQUEST_CANCEL)
                    .hasAuthority(Scopes.PAYMENT_REQUEST_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_PAYMENT_REQUEST_TRANSACTIONS)
                    .hasAuthority(Scopes.PAYMENT_TRANSACTION_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_ADMIN_PAYMENT_REQUESTS_EXPIRE)
                    .hasAuthority(Scopes.ADMIN_PAYMENT_REQUEST_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_TRANSACTIONS)
                    .hasAuthority(Scopes.PAYMENT_TRANSACTION_READ)
                    .requestMatchers(HttpMethod.GET, PATH_TRANSACTION_ID)
                    .hasAuthority(Scopes.PAYMENT_TRANSACTION_READ)
                    .requestMatchers(HttpMethod.GET, PATH_TRANSACTION_HISTORY)
                    .hasAuthority(Scopes.PAYMENT_TRANSACTION_READ)
                    .requestMatchers(HttpMethod.GET, PATH_TRANSACTION_RECEIPT)
                    .hasAuthority(Scopes.PAYMENT_TRANSACTION_READ)
                    .requestMatchers(HttpMethod.POST, PATH_TRANSACTION_CANCEL)
                    .hasAuthority(Scopes.PAYMENT_TRANSACTION_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_TRANSACTION_VERIFY)
                    .hasAuthority(Scopes.PAYMENT_TRANSACTION_VERIFY)
                    .requestMatchers(HttpMethod.GET, PATH_AUDIT_LOGS)
                    .hasAuthority(Scopes.AUDIT_READ)
                    .requestMatchers(HttpMethod.GET, PATH_AUDIT_LOG_ID)
                    .hasAuthority(Scopes.AUDIT_READ)
                    .requestMatchers(HttpMethod.GET, PATH_ADMIN_AUDIT_LOGS)
                    .hasAuthority(Scopes.ADMIN_AUDIT_READ)
                    .requestMatchers(HttpMethod.GET, PATH_ADMIN_NOTIFICATIONS)
                    .hasAuthority(Scopes.ADMIN_NOTIFICATION_READ)
                    .requestMatchers(HttpMethod.GET, PATH_ADMIN_NOTIFICATION_ID)
                    .hasAuthority(Scopes.ADMIN_NOTIFICATION_READ)
                    .requestMatchers(HttpMethod.POST, PATH_ADMIN_NOTIFICATION_REPLAY)
                    .hasAuthority(Scopes.ADMIN_NOTIFICATION_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_MANUAL_PAYMENTS)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_MANUAL_PAYMENTS)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_READ)
                    .requestMatchers(HttpMethod.GET, PATH_MANUAL_PAYMENT_ID)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_READ)
                    .requestMatchers(HttpMethod.POST, PATH_MANUAL_PAYMENT_VALIDATE)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_VALIDATE)
                    .requestMatchers(HttpMethod.POST, PATH_MANUAL_PAYMENT_REJECT)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_VALIDATE)
                    .requestMatchers(HttpMethod.POST, PATH_MANUAL_PAYMENT_CORRECT)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_MANUAL_PAYMENT_CANCEL)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_MANUAL_PAYMENT_EVIDENCES)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_MANUAL_PAYMENT_EVIDENCES)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_READ)
                    .requestMatchers(HttpMethod.GET, PATH_MANUAL_PAYMENT_CORRECTIONS)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_READ)
                    .requestMatchers(HttpMethod.GET, PATH_MANUAL_PAYMENT_HISTORY)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_READ)
                    .requestMatchers(HttpMethod.GET, PATH_MANUAL_PAYMENT_RECEIPT)
                    .hasAuthority(Scopes.MANUAL_PAYMENT_READ)
                    .requestMatchers(HttpMethod.POST, PATH_REFUNDS_ELECTRONIC)
                    .hasAuthority(Scopes.REFUND_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_REFUNDS_MANUAL)
                    .hasAuthority(Scopes.REFUND_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_REFUNDS)
                    .hasAuthority(Scopes.REFUND_READ)
                    .requestMatchers(HttpMethod.GET, PATH_REFUND_ID)
                    .hasAuthority(Scopes.REFUND_READ)
                    .requestMatchers(HttpMethod.POST, PATH_REFUND_CONFIRM)
                    .hasAuthority(Scopes.REFUND_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_REFUND_FAIL)
                    .hasAuthority(Scopes.REFUND_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_REFUND_HISTORY)
                    .hasAuthority(Scopes.REFUND_READ)
                    .requestMatchers(HttpMethod.GET, PATH_REFUND_EVIDENCES)
                    .hasAuthority(Scopes.REFUND_READ)
                    .requestMatchers(HttpMethod.POST, PATH_ADMIN_RECONCILIATION_RUN)
                    .hasAuthority(Scopes.ADMIN_RECONCILIATION_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_ADMIN_RECONCILIATION_IMPORT)
                    .hasAuthority(Scopes.ADMIN_RECONCILIATION_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_ADMIN_RECONCILIATION_VERIFY_PENDING)
                    .hasAuthority(Scopes.ADMIN_RECONCILIATION_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_ADMIN_RECONCILIATION_ANOMALIES)
                    .hasAuthority(Scopes.ADMIN_RECONCILIATION_READ)
                    .requestMatchers(HttpMethod.GET, PATH_ADMIN_RECONCILIATION_ANOMALY_ID)
                    .hasAuthority(Scopes.ADMIN_RECONCILIATION_READ)
                    .requestMatchers(HttpMethod.POST, PATH_ADMIN_RECONCILIATION_ANOMALY_RESOLVE)
                    .hasAuthority(Scopes.ADMIN_RECONCILIATION_WRITE)
                    .requestMatchers(HttpMethod.POST, PATH_ADMIN_PROVIDERS)
                    .hasAuthority(Scopes.ADMIN_PROVIDER_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_ADMIN_PROVIDERS)
                    .hasAuthority(Scopes.ADMIN_PROVIDER_READ)
                    .requestMatchers(HttpMethod.GET, PATH_ADMIN_PROVIDER_ID)
                    .hasAuthority(Scopes.ADMIN_PROVIDER_READ)
                    .requestMatchers(HttpMethod.PUT, PATH_ADMIN_PROVIDER_ID)
                    .hasAuthority(Scopes.ADMIN_PROVIDER_WRITE)
                    .requestMatchers(HttpMethod.PATCH, PATH_ADMIN_PROVIDER_ACTIVATION)
                    .hasAuthority(Scopes.ADMIN_PROVIDER_WRITE)
                    .requestMatchers(HttpMethod.GET, PATH_PAYMENT_METHODS)
                    .hasAuthority(Scopes.PAYMENT_METHOD_READ)
                    .requestMatchers(HttpMethod.GET, "/actuator/metrics", "/actuator/metrics/**")
                    .hasAuthority(Scopes.ADMIN_OBSERVABILITY_READ)
                    .anyRequest()
                    .denyAll())
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
        .sessionManagement(session -> session.sessionCreationPolicy(STATELESS));
    return http.build();
  }
}
