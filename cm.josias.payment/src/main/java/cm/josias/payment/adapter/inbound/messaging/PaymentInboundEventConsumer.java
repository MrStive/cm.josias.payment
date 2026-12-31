package cm.josias.payment.adapter.inbound.messaging;

import com.domeni.kapita.kafka.inbound.KafkaInboundConsumer;
import com.domeni.kapita.kafka.inbound.autoconfigure.KafkaInboundBeanNames;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
public class PaymentInboundEventConsumer {

  private final KafkaInboundConsumer kafkaInboundConsumer;

  public PaymentInboundEventConsumer(KafkaInboundConsumer kafkaInboundConsumer) {
    this.kafkaInboundConsumer = kafkaInboundConsumer;
  }

  @KafkaListener(
      topics = "${payment.messaging.inbound-topic:payment.inbound.events}",
      groupId = "${spring.kafka.consumer.group-id:payment}",
      containerFactory = KafkaInboundBeanNames.LISTENER_CONTAINER_FACTORY)
  public void handle(
      @Payload byte[] raw,
      @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
      @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
      @Header(KafkaHeaders.OFFSET) long offset,
      Acknowledgment acknowledgment) {
    kafkaInboundConsumer.consume(raw, topic, partition, offset, acknowledgment);
  }
}
