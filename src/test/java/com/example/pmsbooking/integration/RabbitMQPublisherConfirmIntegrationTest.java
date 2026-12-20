package com.example.pmsbooking.integration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Import(RabbitMQPublisherConfirmTestConfig.class)
class RabbitMQPublisherConfirmIntegrationTest
        extends AbstractRabbitMQIntegrationTest {

    private static final String EXCHANGE = "integration.confirm.exchange";
    private static final String QUEUE = "integration.confirm.queue";

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    /**
     * Очищаем тестовую очередь после выполнения теста.
     */
    @AfterEach
    void cleanUp() {
        rabbitAdmin.purgeQueue(QUEUE);
    }

    /**
     * Проверяем, что RabbitMQ подтверждает успешную публикацию сообщения.
     */
    @Test
    void shouldReceivePublisherAck() throws Exception {

        CorrelationData correlationData =
                new CorrelationData("publisher-confirm-test");

        Message message = MessageBuilder
                .withBody("Confirm test".getBytes())
                .build();

        rabbitTemplate.send(EXCHANGE, QUEUE, message, correlationData);

        CorrelationData.Confirm confirm =
                correlationData.getFuture().get(5, TimeUnit.SECONDS);

        assertTrue(confirm.isAck(),
                "RabbitMQ должен подтвердить публикацию");

        assertNull(confirm.getReason(),
                "ACK не должен содержать причину отказа");
    }

    /**
     * Проверяем, что RabbitMQ возвращает сообщение,
     * если для routing key отсутствует подходящая очередь.
     */
    @Test
    void shouldReturnMessageWhenNoQueueIsBound() throws Exception {

        CorrelationData correlationData =
                new CorrelationData("publisher-return-test");

        Message message = MessageBuilder
                .withBody("Unroutable message".getBytes())
                .build();

        rabbitTemplate.send(
                EXCHANGE,
                "wrong.routing.key",
                message,
                correlationData
        );

        CorrelationData.Confirm confirm =
                correlationData.getFuture().get(5, TimeUnit.SECONDS);

        ReturnedMessage returned =
                correlationData.getReturned();

        assertTrue(confirm.isAck(),
                "Брокер может подтвердить публикацию даже без маршрутизации");

        assertNotNull(returned,
                "Сообщение должно вернуться из-за отсутствия маршрута");

        assertEquals("wrong.routing.key", returned.getRoutingKey());
    }
}
