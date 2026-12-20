package com.example.pmsbooking.integration;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration
public class RabbitMQPublisherConfirmTestConfig {

    public static final String EXCHANGE = "integration.confirm.exchange";
    public static final String QUEUE = "integration.confirm.queue";

    /**
     * Создаём отдельный Exchange для тестирования Publisher Confirms.
     */
    @Bean
    public DirectExchange confirmTestExchange() {
        return new DirectExchange(EXCHANGE);
    }

    /**
     * Создаём отдельную очередь без Consumer.
     */
    @Bean
    public Queue confirmTestQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    /**
     * Связываем очередь с Exchange по routing key.
     */
    @Bean
    public Binding confirmTestBinding() {
        return BindingBuilder.bind(confirmTestQueue())
                .to(confirmTestExchange())
                .with(QUEUE);
    }
}
