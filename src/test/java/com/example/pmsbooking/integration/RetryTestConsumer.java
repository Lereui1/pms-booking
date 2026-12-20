package com.example.pmsbooking.integration;

import org.springframework.amqp.rabbit.annotation.RabbitListener;

import java.util.concurrent.atomic.AtomicInteger;

public class RetryTestConsumer {

    private final AtomicInteger attempts = new AtomicInteger();

    @RabbitListener(
            queues = "integration.retry.queue",
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void handleMessage(String message) {
        attempts.incrementAndGet();

        throw new RuntimeException("Simulated consumer failure");
    }

    public int getAttempts() {
        return attempts.get();
    }

    public void reset() {
        attempts.set(0);
    }
}
