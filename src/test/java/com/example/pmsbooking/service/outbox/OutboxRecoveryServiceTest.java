package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxRecoveryServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private OutboxRecoveryService outboxRecoveryService;

    /**
     * Создаёт сервис восстановления Outbox-событий.
     * Репозиторий заменяется Mockito-моком, чтобы проверить передаваемый порог времени
     * и результат восстановления без обращения к реальной базе данных.
     */
    @BeforeEach
    void setUp() {
        outboxRecoveryService = new OutboxRecoveryService(outboxEventRepository);
    }

    /**
     * Проверяет, что сервис передаёт в Repository временной порог,
     * установленный на пять минут раньше текущего момента.
     */
    @Test
    void recoverStaleEvents_shouldUseFiveMinuteLockTimeout() {
        ArgumentCaptor<Instant> thresholdCaptor =
                ArgumentCaptor.forClass(Instant.class);

        when(outboxEventRepository.recoverStaleEvents(any(Instant.class)))
                .thenReturn(2);

        Instant beforeCall = Instant.now();

        outboxRecoveryService.recoverStaleEvents();

        Instant afterCall = Instant.now();

        verify(outboxEventRepository).recoverStaleEvents(
                thresholdCaptor.capture()
        );

        Instant actualThreshold = thresholdCaptor.getValue();

        Instant expectedBefore = beforeCall.minus(Duration.ofMinutes(5));
        Instant expectedAfter = afterCall.minus(Duration.ofMinutes(5));

        assertFalse(actualThreshold.isBefore(expectedBefore));
        assertFalse(actualThreshold.isAfter(expectedAfter));
    }

    /**
     * Проверяет, что сервис возвращает количество восстановленных событий,
     * полученное непосредственно от Repository.
     */
    @Test
    void recoverStaleEvents_shouldReturnRecoveredEventsCount() {
        when(outboxEventRepository.recoverStaleEvents(any(Instant.class)))
                .thenReturn(3);

        int recoveredCount = outboxRecoveryService.recoverStaleEvents();

        assertEquals(3, recoveredCount);

        verify(outboxEventRepository).recoverStaleEvents(any(Instant.class));
    }

    /**
     * Проверяет, что если устаревших PROCESSING-событий нет,
     * сервис корректно возвращает ноль.
     */
    @Test
    void recoverStaleEvents_shouldReturnZeroWhenNoEventsRecovered() {
        when(outboxEventRepository.recoverStaleEvents(any(Instant.class)))
                .thenReturn(0);

        int recoveredCount = outboxRecoveryService.recoverStaleEvents();

        assertEquals(0, recoveredCount);

        verify(outboxEventRepository).recoverStaleEvents(any(Instant.class));
    }
}
