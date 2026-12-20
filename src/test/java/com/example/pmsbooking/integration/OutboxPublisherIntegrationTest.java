package com.example.pmsbooking.integration;

import com.example.pmsbooking.entity.OutboxEvent;
import com.example.pmsbooking.entity.OutboxStatus;
import com.example.pmsbooking.event.BookingCreatedEvent;
import com.example.pmsbooking.repository.OutboxEventRepository;
import com.example.pmsbooking.service.outbox.OutboxPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OutboxPublisherIntegrationTest
        extends AbstractRabbitMQIntegrationTest {

    private static final String EXCHANGE =
            "integration.outbox.exchange";

    private static final String QUEUE =
            "integration.outbox.queue";

    private static final String ROUTING_KEY =
            "integration.outbox.created";

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private OutboxPublisher outboxPublisher;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * Подготавливаем отдельную очередь Outbox
     * и очищаем данные перед тестом.
     */
    @BeforeEach
    void setUp() {
        DirectExchange exchange = new DirectExchange(EXCHANGE);
        Queue queue = new Queue(QUEUE, true);

        rabbitAdmin.declareExchange(exchange);
        rabbitAdmin.declareQueue(queue);
        rabbitAdmin.declareBinding(
                BindingBuilder.bind(queue)
                        .to(exchange)
                        .with(ROUTING_KEY)
        );

        rabbitAdmin.purgeQueue(QUEUE);
        outboxEventRepository.deleteAll();
    }

    /**
     * Проверяем публикацию Outbox-события
     * и изменение его статуса на PUBLISHED.
     */
    @Test
    void shouldPublishOutboxEventAndMarkItAsPublished() {

        BookingCreatedEvent bookingEvent = new BookingCreatedEvent(
                100L,
                200L,
                300L,
                400L,
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 25),
                LocalDateTime.now()
        );

        OutboxEvent outboxEvent = new OutboxEvent(
                UUID.randomUUID(),
                "BOOKING",
                100L,
                "BookingCreatedEvent",
                objectMapper.valueToTree(bookingEvent),
                EXCHANGE,
                ROUTING_KEY
        );

        OutboxEvent savedEvent =
                outboxEventRepository.saveAndFlush(outboxEvent);

        outboxPublisher.publishBatch(10);

        OutboxEvent publishedEvent =
                outboxEventRepository.findById(savedEvent.getId())
                        .orElseThrow();

        assertEquals(OutboxStatus.PUBLISHED, publishedEvent.getStatus());
        assertEquals(0, publishedEvent.getAttempts());
        assertNotNull(publishedEvent.getPublishedAt());
        assertNull(publishedEvent.getLastError());

        Message receivedMessage =
                rabbitTemplate.receive(QUEUE, 5000);

        assertNotNull(
                receivedMessage,
                "RabbitMQ должен получить опубликованное сообщение"
        );
    }

    /**
     * Проверяем, что RabbitMQ RETURN не позволяет отметить Outbox-событие как PUBLISHED.
     */
    @Test
    void shouldKeepOutboxEventPendingWhenMessageIsReturned() {
        //Arrange — создаём событие с неправильным routing key.
        BookingCreatedEvent bookingEvent = new BookingCreatedEvent(
                101L,
                201L,
                301L,
                401L,
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 25),
                LocalDateTime.now()
        );

        String invalidRoutingKey = "integration.outbox.invalid";

        OutboxEvent outboxEvent = new OutboxEvent(
                UUID.randomUUID(),
                "BOOKING",
                101L,
                "BookingCreatedEvent",
                objectMapper.valueToTree(bookingEvent),
                EXCHANGE,
                invalidRoutingKey
        );

        OutboxEvent savedEvent = outboxEventRepository.saveAndFlush(outboxEvent);

        //Act — публикуем событие.
        outboxPublisher.publishBatch(10);

        //Assert — проверяем результат обработки RETURN.
        OutboxEvent failedEvent = outboxEventRepository
                .findById(savedEvent.getId())
                .orElseThrow();

        assertEquals(OutboxStatus.PENDING, failedEvent.getStatus());
        assertEquals(1, failedEvent.getAttempts());
        assertNotNull(failedEvent.getLastError());
        assertTrue(
                failedEvent.getLastError().contains("RETURN"),
                "Ошибка должна содержать информацию о RabbitMQ RETURN"
        );
        assertNull(failedEvent.getLockedAt());
        assertNull(failedEvent.getPublishedAt());
    }
}
