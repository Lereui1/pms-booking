package com.example.pmsbooking.service.outbox;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

public record OutboxMessage(
        Long id,
        UUID eventId,
        String aggregateType,
        Long aggregateId,
        String eventType,
        JsonNode payload,
        String exchange,
        String routingKey,
        int attempts
) {}
