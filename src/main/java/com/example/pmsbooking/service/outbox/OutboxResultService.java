package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.entity.OutboxEvent;
import com.example.pmsbooking.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class OutboxResultService {

    private static final int MAX_ATTEMPTS = 5;
    private static final long RETRY_DELAY_SECONDS = 2;

    private final OutboxEventRepository outboxEventRepository;

    public OutboxResultService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public void markAsPublished(Long eventId) {
        OutboxEvent event = getEvent(eventId);
        event.markAsPublished();
    }

    @Transactional
    public void handleFailure(Long eventId, String error) {
        OutboxEvent event = getEvent(eventId);

        if (event.getAttempts() + 1 >= MAX_ATTEMPTS) {
            event.markAsFailed(error);
            return;
        }

        event.scheduleRetry(
                Instant.now().plusSeconds(RETRY_DELAY_SECONDS),
                error
        );
    }

    private OutboxEvent getEvent(Long eventId) {
        return outboxEventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Outbox event not found: " + eventId
                ));
    }
}
