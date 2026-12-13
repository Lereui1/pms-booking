package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.entity.OutboxEvent;
import com.example.pmsbooking.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class OutboxClaimService {

    private final OutboxEventRepository outboxEventRepository;

    public OutboxClaimService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public List<OutboxMessage> claimPendingEvents(int batchSize) {
        List<OutboxEvent> events =
                outboxEventRepository.findPendingEventsForUpdate(
                        Instant.now(),
                        batchSize
                );

        return events.stream()
                .map(event -> {
                    event.markAsProcessing();

                    return new OutboxMessage(
                            event.getId(),
                            event.getEventId(),
                            event.getAggregateType(),
                            event.getAggregateId(),
                            event.getEventType(),
                            event.getPayload(),
                            event.getExchange(),
                            event.getRoutingKey(),
                            event.getAttempts()
                    );
                })
                .toList();
    }
}
