package com.example.pmsbooking.integration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;

@SpringBootTest
@ActiveProfiles("integration")
@Import(RabbitMQRetryTestConfig.class)
public abstract class AbstractRabbitMQIntegrationTest {

    private static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:18")
                    .withDatabaseName("pms_booking_test")
                    .withUsername("test")
                    .withPassword("test");

    private static final RabbitMQContainer rabbitMQ =
            new RabbitMQContainer("rabbitmq:4-management");

    // Запускаем контейнеры один раз для всего набора integration tests.
    static {
        postgres.start();
        rabbitMQ.start();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);

        registry.add("spring.rabbitmq.host", rabbitMQ::getHost);
        registry.add("spring.rabbitmq.port", rabbitMQ::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbitMQ::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitMQ::getAdminPassword);

        registry.add("spring.rabbitmq.publisher-confirm-type", () -> "correlated");
        registry.add("spring.rabbitmq.publisher-returns", () -> true);
        registry.add("spring.rabbitmq.template.mandatory", () -> true);
        registry.add("spring.rabbitmq.dynamic", () -> true);

        registry.add("outbox.publisher.fixed-delay", () -> "3600000");
        registry.add("outbox.recovery.fixed-delay", () -> "3600000");

        registry.add(
                "jwt.secret",
                () -> "integration-test-secret-key-at-least-32-characters"
        );
    }
}
