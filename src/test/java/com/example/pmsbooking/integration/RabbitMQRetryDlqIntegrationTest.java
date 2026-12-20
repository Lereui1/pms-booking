package com.example.pmsbooking.integration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(RabbitMQRetryTestConfig.class)
class RabbitMQRetryDlqIntegrationTest extends AbstractRabbitMQIntegrationTest {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private RetryTestConsumer retryTestConsumer;

    /**
     * Проверяем, что сообщение после трёх неудачных попыток
     * обработки попадает в DLQ.
     */
    @Test
    void shouldRetryMessageThreeTimesAndSendItToDlq() throws InterruptedException {

        String message = "Poison message";

        retryTestConsumer.reset();

        rabbitTemplate.convertAndSend(
                RabbitMQRetryTestConfig.EXCHANGE,
                RabbitMQRetryTestConfig.QUEUE,
                message
        );

        long deadline = System.currentTimeMillis() + 15_000;

        String deadLetterMessage = null;

        while (System.currentTimeMillis() < deadline) {
            org.springframework.amqp.core.Message receivedMessage =
                    rabbitTemplate.receive(
                            RabbitMQRetryTestConfig.DLQ,
                            500
                    );

            if (receivedMessage != null) {
                deadLetterMessage = new String(
                        receivedMessage.getBody(),
                        java.nio.charset.StandardCharsets.UTF_8
                );
                break;
            }

            Thread.sleep(100);
        }

        assertNotNull(deadLetterMessage, "Сообщение не попало в DLQ");
        assertEquals("\"" + message + "\"", deadLetterMessage);
        assertEquals(3, retryTestConsumer.getAttempts(),
                "Consumer должен получить ровно три попытки");
    }

    /**
     * Удаляем сообщения из тестовых очередей после выполнения теста.
     */
    @AfterEach
    void cleanUp() {
        rabbitAdmin.purgeQueue(RabbitMQRetryTestConfig.QUEUE);
        rabbitAdmin.purgeQueue(RabbitMQRetryTestConfig.DLQ);
    }
}
