package cm.josias.payment.e2e.steps;

import cm.josias.payment.PaymentApplication;
import cm.josias.payment.e2e.E2eKafkaConfiguration;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@ActiveProfiles({"e2e"})
@CucumberContextConfiguration
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = {PaymentApplication.class, E2eKafkaConfiguration.class})
public class CucumberSpringConfiguration {

  private static final PostgreSQLContainer POSTGRES;
  private static final KafkaContainer KAFKA;

  static {
    POSTGRES =
        new PostgreSQLContainer(DockerImageName.parse("postgres:17"))
            .withDatabaseName("payment")
            .withUsername("payment")
            .withPassword("payment");
    KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka-native:3.8.0"));
    POSTGRES.start();
    KAFKA.start();
    Runtime.getRuntime()
        .addShutdownHook(
            new Thread(
                () -> {
                  KAFKA.stop();
                  POSTGRES.stop();
                }));
  }

  @DynamicPropertySource
  static void overrideProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
    registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
  }
}
