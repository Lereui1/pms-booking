package com.example.pmsbooking.service.outbox;

import com.example.pmsbooking.event.BookingCreatedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@Profile("!test")
public class OutboxPublisher {

    private static final Logger log =
            LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxClaimService claimService;
    private final OutboxResultService resultService;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public OutboxPublisher(
            OutboxClaimService claimService,
            OutboxResultService resultService,
            RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper
    ) {
        this.claimService = claimService;
        this.resultService = resultService;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void publishBatch(int batchSize) {
        List<OutboxMessage> messages =
                claimService.claimPendingEvents(batchSize);

        for (OutboxMessage message : messages) {
            publish(message);
        }
    }

    private void publish(OutboxMessage message) {
        String failureReason = null;
        boolean interrupted = false;

        try {
            BookingCreatedEvent event =
                    objectMapper.treeToValue(
                            message.payload(),
                            BookingCreatedEvent.class
                    );

            CorrelationData correlationData =
                    new CorrelationData("outbox-" + message.id());

            rabbitTemplate.convertAndSend(
                    message.exchange(),
                    message.routingKey(),
                    event,
                    correlationData
            );

            CorrelationData.Confirm confirm =
                    correlationData.getFuture().get(10, TimeUnit.SECONDS);

            if (!confirm.isAck()) {
                failureReason = "RabbitMQ NACK: " + confirm.getReason();
            } else {
                ReturnedMessage returned = correlationData.getReturned();

                if (returned != null) {
                    failureReason = "RabbitMQ RETURN: "
                            + returned.getReplyCode()
                            + " " + returned.getReplyText();
                }
            }

        } catch (InterruptedException exception) {
            interrupted = true;
            failureReason = "Publishing interrupted";

        } catch (Exception exception) {
            log.error(
                    "Outbox publishing failed: id={}",
                    message.id(),
                    exception
            );

            failureReason = exception.getMessage() != null
                    ? exception.getMessage()
                    : exception.getClass().getSimpleName();
        }

        try {
            if (failureReason == null) {
                resultService.markAsPublished(message.id());

                log.info(
                        "Outbox event published: id={}",
                        message.id()
                );
            } else {
                resultService.handleFailure(
                        message.id(),
                        failureReason
                );
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
