CREATE TABLE outbox_events (
                               id BIGSERIAL PRIMARY KEY,
                               event_id UUID NOT NULL,
                               aggregate_type VARCHAR(50) NOT NULL,
                               aggregate_id BIGINT NOT NULL,
                               event_type VARCHAR(100) NOT NULL,
                               payload JSONB NOT NULL,
                               exchange VARCHAR(255) NOT NULL,
                               routing_key VARCHAR(255) NOT NULL,
                               status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                               attempts INTEGER NOT NULL DEFAULT 0,
                               next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               last_error TEXT,
                               created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               published_at TIMESTAMP WITH TIME ZONE,
                               locked_at TIMESTAMP WITH TIME ZONE,

                               CONSTRAINT chk_outbox_events_status
                                   CHECK (status IN ('PENDING', 'PROCESSING', 'PUBLISHED', 'FAILED')),

                               CONSTRAINT chk_outbox_events_attempts
                                   CHECK (attempts >= 0),

                               CONSTRAINT uk_outbox_events_event_exchange_routing
                                   UNIQUE (event_id, exchange, routing_key)
);

CREATE INDEX idx_outbox_events_pending
    ON outbox_events (next_attempt_at, created_at)
    WHERE status = 'PENDING';

CREATE INDEX idx_outbox_events_aggregate
    ON outbox_events (aggregate_type, aggregate_id);
