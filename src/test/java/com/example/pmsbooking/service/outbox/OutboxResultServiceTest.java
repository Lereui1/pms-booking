package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.entity.OutboxEvent;
import com.example.pmsbooking.entity.OutboxStatus;
import com.example.pmsbooking.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxResultServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private OutboxResultService outboxResultService;

    private OutboxEvent event;

    /**
     * Подготавливает сервис и тестовое Outbox-событие в начальном состоянии PENDING.
     * Репозиторий заменяется Mockito-моком для изолированной проверки бизнес-логики.
     */
    @BeforeEach
    void setUp() {
        outboxResultService = new OutboxResultService(outboxEventRepository);

        event = new OutboxEvent(
                UUID.randomUUID(),
                "BOOKING",
                1L,
                "BOOKING_CREATED",
                null,
                "booking.exchange",
                "booking.created.task"
        );
    }

    /**
     * Проверяет, что после успешной публикации Outbox-событие получает статус PUBLISHED,
     * фиксирует время публикации и очищает информацию о предыдущей ошибке и блокировке.
     */
    @Test
    void markAsPublished_shouldSetPublishedStatus() {
        when(outboxEventRepository.findById(1L))
                .thenReturn(Optional.of(event));

        outboxResultService.markAsPublished(1L);

        assertEquals(OutboxStatus.PUBLISHED, event.getStatus());
        assertNotNull(event.getPublishedAt());
        assertNull(event.getLastError());
        assertNull(event.getLockedAt());

        verify(outboxEventRepository).findById(1L);
    }

    /**
     * Проверяет, что при ошибке публикации и количестве попыток ниже установленного лимита
     * событие возвращается в PENDING, увеличивает счётчик попыток и сохраняет время следующей попытки.
     */
    @Test
    void handleFailure_shouldScheduleRetryWhenAttemptsBelowLimit() {
        when(outboxEventRepository.findById(1L))
                .thenReturn(Optional.of(event));

        outboxResultService.handleFailure(1L, "RabbitMQ NACK");

        assertEquals(OutboxStatus.PENDING, event.getStatus());
        assertEquals(1, event.getAttempts());
        assertEquals("RabbitMQ NACK", event.getLastError());
        assertNull(event.getLockedAt());
        assertNotNull(event.getNextAttemptAt());

        verify(outboxEventRepository).findById(1L);
    }

    /**
     * Проверяет, что после достижения пятой неудачной попытки публикации
     * Outbox-событие получает статус FAILED и сохраняет последнюю ошибку.
     */
    @Test
    void handleFailure_shouldMarkAsFailedAfterMaxAttempts() {
        for (int i = 0; i < 4; i++) {
            event.scheduleRetry(
                    event.getNextAttemptAt(),
                    "Previous failure"
            );
        }

        when(outboxEventRepository.findById(1L))
                .thenReturn(Optional.of(event));

        outboxResultService.handleFailure(1L, "Fifth failure");

        assertEquals(OutboxStatus.FAILED, event.getStatus());
        assertEquals(5, event.getAttempts());
        assertEquals("Fifth failure", event.getLastError());
        assertNull(event.getLockedAt());

        verify(outboxEventRepository).findById(1L);
    }

    /**
     * Проверяет, что сервис выбрасывает IllegalArgumentException,
     * если запрошенное Outbox-событие отсутствует в базе данных.
     */
    @Test
    void markAsPublished_shouldThrowWhenEventNotFound() {
        when(outboxEventRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> outboxResultService.markAsPublished(1L)
        );
    }
}
