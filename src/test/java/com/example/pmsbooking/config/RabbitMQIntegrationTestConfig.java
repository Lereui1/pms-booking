package com.example.pmsbooking.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@TestConfiguration(proxyBeanMethods = false)
public class RabbitMQIntegrationTestConfig {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:18")
                    .withDatabaseName("pms_booking_test")
                    .withUsername("test")
                    .withPassword("test");

    @Container
    static final RabbitMQContainer rabbitMQ =
            new RabbitMQContainer("rabbitmq:4-management");

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {

        //PostgreSQL: подключаем Spring к тестовой базе данных.
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);

        //RabbitMQ: используем динамический порт контейнера.
        registry.add("spring.rabbitmq.host", rabbitMQ::getHost);
        registry.add("spring.rabbitmq.port", rabbitMQ::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbitMQ::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbitMQ::getAdminPassword);

        //Включаем подтверждения публикации и возврат недоставленных сообщений.
        registry.add("spring.rabbitmq.publisher-confirm-type", () -> "correlated");
        registry.add("spring.rabbitmq.publisher-returns", () -> true);
        registry.add("spring.rabbitmq.template.mandatory", () -> true);

        //Тесты управляют публикацией самостоятельно.
        registry.add("outbox.publisher.fixed-delay", () -> "3600000");
        registry.add("outbox.recovery.fixed-delay", () -> "3600000");

        //Секрет для загрузки Spring Security/JWT.
        registry.add(
                "jwt.secret",
                () -> "integration-test-secret-key-at-least-32-characters"
        );
    }
}
