package com.example.pmsbooking.service.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Profile("!test & !integration")
public class OutboxScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxScheduler.class);

    private final OutboxPublisher outboxPublisher;
    private final OutboxRecoveryService recoveryService;

    public OutboxScheduler(
            OutboxPublisher outboxPublisher,
            OutboxRecoveryService recoveryService
    ) {
        this.outboxPublisher = outboxPublisher;
        this.recoveryService = recoveryService;
    }

    @Scheduled(fixedDelayString = "${outbox.publisher.fixed-delay:1000}")
    public void publishPendingEvents() {
        try {
            outboxPublisher.publishBatch(10);
        } catch (Exception exception) {
            log.error("Outbox scheduler execution failed", exception);
        }
    }

    @Scheduled(fixedDelayString = "${outbox.recovery.fixed-delay:60000}")
    public void recoverStaleEvents() {
        try {
            int recovered = recoveryService.recoverStaleEvents();

            if (recovered > 0) {
                log.warn("Recovered {} stale Outbox events", recovered);
            }
        } catch (Exception exception) {
            log.error("Outbox recovery execution failed", exception);
        }
    }
}
