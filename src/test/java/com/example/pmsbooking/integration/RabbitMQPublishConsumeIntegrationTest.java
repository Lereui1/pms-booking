package com.example.pmsbooking.integration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class RabbitMQPublishConsumeIntegrationTest
        extends AbstractRabbitMQIntegrationTest {

    private static final String TEST_QUEUE = "integration.test.queue";

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    /**
     * Подготавливаем отдельную временную очередь,
     * чтобы не затрагивать рабочие очереди приложения.
     */
    @Test
    void shouldPublishAndReceiveMessage() {
        //Arrange — создаём тестовую очередь.
        Queue queue = new Queue(TEST_QUEUE, true, false, true);
        rabbitAdmin.declareQueue(queue);

        //Тестовая строка, которая проверяет работу RabbitMQ.
        String message = "Hello from RabbitMQ integration test";

        //Act — отправляем сообщение через настоящий RabbitMQ.
        rabbitTemplate.convertAndSend(TEST_QUEUE, message);

        Object receivedMessage =
                rabbitTemplate.receiveAndConvert(TEST_QUEUE, 5000);

        //Assert — проверяем, что получили именно отправленное сообщение.
        assertNotNull(receivedMessage);
        assertEquals(message, receivedMessage);
    }

    /**
     * Удаляем временную очередь после теста,
     * чтобы состояние RabbitMQ не влияло на другие тесты.
     */
    @AfterEach
    void cleanUp() {
        rabbitAdmin.deleteQueue(TEST_QUEUE);
    }
}
