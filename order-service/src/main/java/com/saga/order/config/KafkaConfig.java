package com.saga.order.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Value("${kafka.topic.order.created}")
    private String orderCreatedTopic;

    @Value("${kafka.topic.order.cancelled}")
    private String orderCancelledTopic;

    @Value("${kafka.topic.order.completed}")
    private String orderCompletedTopic;

    @Value("${kafka.topic.payment.processed}")
    private String paymentProcessedTopic;

    @Value("${kafka.topic.inventory.reserved}")
    private String inventoryReservedTopic;

    @Value("${kafka.topic.shipping.created}")
    private String shippingCreatedTopic;

    @Value("${kafka.topic.shipping.create}")
    private String shippingCreateTopic;

    @Bean
    public NewTopic orderCreatedTopic() {
        return TopicBuilder.name(orderCreatedTopic).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic orderCancelledTopic() {
        return TopicBuilder.name(orderCancelledTopic).partitions(1).replicas(1).build();
    }

    @Bean
    public NewTopic orderCompletedTopic() {
        return TopicBuilder.name(orderCompletedTopic).partitions(1).replicas(1).build();
    }
}
