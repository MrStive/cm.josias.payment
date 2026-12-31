package cm.josias.payment.e2e;

import static io.cucumber.spring.CucumberTestContext.SCOPE_CUCUMBER_GLUE;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Scope;
import org.springframework.kafka.config.TopicBuilder;
import tools.jackson.databind.ObjectMapper;

@TestConfiguration
public class E2eKafkaConfiguration {

  @Bean
  NewTopic domainEventsTopic(
      @Value("${payment.messaging.domain-events-topic:payment.domain.events}") String topic) {
    return TopicBuilder.name(topic).partitions(1).replicas(1).build();
  }

  @Bean
  NewTopic inboundEventsTopic(
      @Value("${payment.messaging.inbound-topic:payment.inbound.events}") String topic) {
    return TopicBuilder.name(topic).partitions(1).replicas(1).build();
  }

  @Bean
  TestGatewayProvider testGatewayProvider(ObjectMapper objectMapper) {
    return new TestGatewayProvider(objectMapper);
  }

  @Bean
  KafkaEventVerifier kafkaEventVerifier(ObjectMapper objectMapper) {
    return new KafkaEventVerifier(objectMapper);
  }

  @Bean
  @Scope(SCOPE_CUCUMBER_GLUE)
  HttpClient httpClient(ObjectMapper objectMapper) {
    return new HttpClient(objectMapper);
  }
}
