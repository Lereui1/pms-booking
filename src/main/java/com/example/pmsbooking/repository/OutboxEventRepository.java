package com.example.pmsbooking.repository;

import com.example.pmsbooking.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    @Query(value = """
            SELECT *
            FROM outbox_events
            WHERE status = 'PENDING'
              AND next_attempt_at <= :now
            ORDER BY created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEvent> findPendingEventsForUpdate(
            @Param("now") Instant now,
            @Param("batchSize") int batchSize
    );

    @Modifying
    @Query(value = """
            UPDATE outbox_events
            SET status = 'PENDING',
                locked_at = NULL,
                next_attempt_at = CURRENT_TIMESTAMP,
                last_error = 'Recovered stale PROCESSING event'
            WHERE status = 'PROCESSING'
              AND locked_at < :threshold
            """, nativeQuery = true)
    int recoverStaleEvents(@Param("threshold") Instant threshold);
}
