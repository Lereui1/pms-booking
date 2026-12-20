package com.example.pmsbooking.integration;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;

@TestConfiguration
@EnableRabbit
public class RabbitMQRetryTestConfig {

    public static final String EXCHANGE = "integration.retry.exchange";
    public static final String QUEUE = "integration.retry.queue";
    public static final String DLX = "integration.retry.dlx";
    public static final String DLQ = "integration.retry.dlq";

    @Bean
    public RetryTestConsumer retryTestConsumer() {
        return new RetryTestConsumer();
    }

    @Bean
    public DirectExchange retryTestExchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    public DirectExchange retryTestDeadLetterExchange() {
        return new DirectExchange(DLX);
    }

    @Bean
    public Queue retryTestQueue() {
        return QueueBuilder.durable(QUEUE)
                .deadLetterExchange(DLX)
                .deadLetterRoutingKey(DLQ)
                .build();
    }

    @Bean
    public Queue retryTestDeadLetterQueue() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Binding retryTestBinding() {
        return BindingBuilder.bind(retryTestQueue())
                .to(retryTestExchange())
                .with(QUEUE);
    }

    @Bean
    public Binding retryTestDeadLetterBinding() {
        return BindingBuilder.bind(retryTestDeadLetterQueue())
                .to(retryTestDeadLetterExchange())
                .with(DLQ);
    }
}
