package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.entity.OutboxEvent;
import com.example.pmsbooking.entity.OutboxStatus;
import com.example.pmsbooking.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxClaimServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private OutboxClaimService outboxClaimService;

    private OutboxEvent event;

    /**
     * Подготавливает сервис и тестовое Outbox-событие в начальном состоянии PENDING.
     * Репозиторий заменяется Mockito-моком для изолированной проверки логики получения событий.
     */
    @BeforeEach
    void setUp() {
        outboxClaimService = new OutboxClaimService(outboxEventRepository);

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
     * Проверяет, что сервис получает ожидающее публикации событие,
     * переводит его в PROCESSING и возвращает OutboxMessage со всеми необходимыми данными.
     */
    @Test
    void claimPendingEvents_shouldMarkEventsAsProcessingAndReturnMessages() {
        when(outboxEventRepository.findPendingEventsForUpdate(
                any(Instant.class),
                eq(10)
        )).thenReturn(List.of(event));

        List<OutboxMessage> messages =
                outboxClaimService.claimPendingEvents(10);

        assertEquals(1, messages.size());

        OutboxMessage message = messages.get(0);

        assertEquals(event.getId(), message.id());
        assertEquals(event.getEventId(), message.eventId());
        assertEquals(event.getAggregateType(), message.aggregateType());
        assertEquals(event.getAggregateId(), message.aggregateId());
        assertEquals(event.getEventType(), message.eventType());
        assertEquals(event.getPayload(), message.payload());
        assertEquals(event.getExchange(), message.exchange());
        assertEquals(event.getRoutingKey(), message.routingKey());
        assertEquals(event.getAttempts(), message.attempts());

        assertEquals(OutboxStatus.PROCESSING, event.getStatus());
        assertNotNull(event.getLockedAt());

        verify(outboxEventRepository).findPendingEventsForUpdate(
                any(Instant.class),
                eq(10)
        );
    }

    /**
     * Проверяет, что при отсутствии ожидающих публикации событий
     * сервис возвращает пустой список и не пытается обрабатывать записи.
     */
    @Test
    void claimPendingEvents_shouldReturnEmptyListWhenNoEventsFound() {
        when(outboxEventRepository.findPendingEventsForUpdate(
                any(Instant.class),
                eq(10)
        )).thenReturn(List.of());

        List<OutboxMessage> messages =
                outboxClaimService.claimPendingEvents(10);

        assertTrue(messages.isEmpty());

        verify(outboxEventRepository).findPendingEventsForUpdate(
                any(Instant.class),
                eq(10)
        );
    }
}
