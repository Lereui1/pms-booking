package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.event.BookingCreatedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxPublisherTest {

    @Mock
    private OutboxClaimService claimService;

    @Mock
    private OutboxResultService resultService;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private ObjectMapper objectMapper;

    private OutboxPublisher outboxPublisher;

    private OutboxMessage message;

    /**
     * Подготавливает зависимости OutboxPublisher и тестовое сообщение BookingCreatedEvent.
     * Используется реальный ObjectMapper, чтобы проверить преобразование JSON payload
     * в объект события перед отправкой в RabbitMQ.
     */
    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();

        outboxPublisher = new OutboxPublisher(
                claimService,
                resultService,
                rabbitTemplate,
                objectMapper
        );

        BookingCreatedEvent event = new BookingCreatedEvent(
                1L,
                2L,
                3L,
                4L,
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 25),
                LocalDateTime.of(2026, 12, 13, 20, 0)
        );

        message = new OutboxMessage(
                10L,
                UUID.randomUUID(),
                "BOOKING",
                1L,
                "BOOKING_CREATED",
                objectMapper.valueToTree(event),
                "booking.exchange",
                "booking.created.task",
                0
        );
    }

    /**
     * Проверяет успешную публикацию события:
     * RabbitMQ возвращает ACK, сообщение считается опубликованным,
     * а OutboxResultService получает команду установить статус PUBLISHED.
     */
    @Test
    void publishBatch_shouldMarkEventAsPublishedWhenRabbitMqAckReceived() {
        when(claimService.claimPendingEvents(10))
                .thenReturn(List.of(message));

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(true, null)
            );

            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(BookingCreatedEvent.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publishBatch(10);

        verify(rabbitTemplate).convertAndSend(
                eq("booking.exchange"),
                eq("booking.created.task"),
                any(BookingCreatedEvent.class),
                any(CorrelationData.class)
        );

        verify(resultService).markAsPublished(10L);
        verify(resultService, never()).handleFailure(anyLong(), anyString());
    }

    /**
     * Проверяет обработку отрицательного Publisher Confirm:
     * при получении NACK событие не считается опубликованным,
     * а OutboxResultService получает информацию об ошибке для повторной попытки.
     */
    @Test
    void publishBatch_shouldHandleFailureWhenRabbitMqNackReceived() {
        when(claimService.claimPendingEvents(10))
                .thenReturn(List.of(message));

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(false, "Broker rejected message")
            );

            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(BookingCreatedEvent.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publishBatch(10);

        verify(resultService).handleFailure(
                10L,
                "RabbitMQ NACK: Broker rejected message"
        );

        verify(resultService, never()).markAsPublished(anyLong());
    }

    /**
     * Проверяет обработку ситуации, когда RabbitMQ принял публикацию,
     * но не смог маршрутизировать сообщение в очередь (NO_ROUTE).
     * Несмотря на ACK, событие не должно получать статус PUBLISHED.
     */
    @Test
    void publishBatch_shouldHandleFailureWhenMessageReturned() {
        when(claimService.claimPendingEvents(10))
                .thenReturn(List.of(message));

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);

            correlationData.setReturned(
                    new ReturnedMessage(
                            new Message(new byte[0], new MessageProperties()),
                            312,
                            "NO_ROUTE",
                            "booking.exchange",
                            "booking.invalid.test"
                    )
            );

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(true, null)
            );

            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(BookingCreatedEvent.class),
                any(CorrelationData.class)
        );

        outboxPublisher.publishBatch(10);

        verify(resultService).handleFailure(
                10L,
                "RabbitMQ RETURN: 312 NO_ROUTE"
        );

        verify(resultService, never()).markAsPublished(anyLong());
    }

    /**
     * Проверяет обработку исключения при отправке сообщения в RabbitMQ.
     * Сервис должен передать текст исключения в OutboxResultService,
     * чтобы событие могло быть повторно опубликовано.
     */
    @Test
    void publishBatch_shouldHandleFailureWhenPublishingThrowsException() {
        when(claimService.claimPendingEvents(10))
                .thenReturn(List.of(message));

        doThrow(new RuntimeException("RabbitMQ connection error"))
                .when(rabbitTemplate)
                .convertAndSend(
                        anyString(),
                        anyString(),
                        any(BookingCreatedEvent.class),
                        any(CorrelationData.class)
                );

        outboxPublisher.publishBatch(10);

        verify(resultService).handleFailure(
                10L,
                "RabbitMQ connection error"
        );

        verify(resultService, never()).markAsPublished(anyLong());
    }

    /**
     * Проверяет, что при отсутствии событий для публикации
     * OutboxPublisher не обращается к RabbitTemplate и не обновляет результаты публикации.
     */
    @Test
    void publishBatch_shouldDoNothingWhenNoMessagesFound() {
        when(claimService.claimPendingEvents(10))
                .thenReturn(List.of());

        outboxPublisher.publishBatch(10);

        verifyNoInteractions(rabbitTemplate, resultService);
    }

    /**
     * Проверяет обработку прерывания потока во время ожидания Publisher Confirm.
     * Сервис должен восстановить interrupt-флаг текущего потока
     * и передать информацию об ошибке в OutboxResultService.
     */
    @Test
    void publishBatch_shouldRestoreInterruptFlagWhenPublishingInterrupted() {
        try {
            when(claimService.claimPendingEvents(10))
                    .thenReturn(List.of(message));

            doAnswer(invocation -> {
                //Имитируем прерывание потока непосредственно перед ожиданием ACK
                Thread.currentThread().interrupt();
                return null;
            }).when(rabbitTemplate).convertAndSend(
                    anyString(),
                    anyString(),
                    any(BookingCreatedEvent.class),
                    any(CorrelationData.class)
            );

            outboxPublisher.publishBatch(10);

            assertTrue(Thread.currentThread().isInterrupted());

            verify(resultService).handleFailure(
                    10L,
                    "Publishing interrupted"
            );

            verify(resultService, never()).markAsPublished(anyLong());

        } finally {
            //Сбрасываем interrupt-флаг, чтобы он не влиял на другие тесты
            Thread.interrupted();
        }
    }

    /**
     * Проверяет, что ошибка при обновлении Outbox после успешной публикации
     * не воспринимается как ошибка RabbitMQ и не вызывает повторную обработку
     * публикации через handleFailure().
     */
    @Test
    void publishBatch_shouldPropagateExceptionWhenMarkingAsPublishedFails() {
        when(claimService.claimPendingEvents(10))
                .thenReturn(List.of(message));

        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);

            correlationData.getFuture().complete(
                    new CorrelationData.Confirm(true, null)
            );

            return null;
        }).when(rabbitTemplate).convertAndSend(
                anyString(),
                anyString(),
                any(BookingCreatedEvent.class),
                any(CorrelationData.class)
        );

        doThrow(new RuntimeException("Database unavailable"))
                .when(resultService)
                .markAsPublished(10L);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> outboxPublisher.publishBatch(10)
        );

        assertEquals("Database unavailable", exception.getMessage());

        verify(resultService).markAsPublished(10L);

        verify(resultService, never()).handleFailure(
                anyLong(),
                anyString()
        );
    }
}
