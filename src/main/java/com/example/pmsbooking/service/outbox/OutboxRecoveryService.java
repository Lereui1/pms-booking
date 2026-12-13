package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class OutboxRecoveryService {

    private static final long LOCK_TIMEOUT_MINUTES = 5;

    private final OutboxEventRepository outboxEventRepository;

    public OutboxRecoveryService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public int recoverStaleEvents() {
        Instant threshold = Instant.now()
                .minus(LOCK_TIMEOUT_MINUTES, ChronoUnit.MINUTES);

        return outboxEventRepository.recoverStaleEvents(threshold);
    }
}
