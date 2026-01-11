package com.saga.order.producer;

import com.saga.common.events.CreateShippingEvent;
import com.saga.common.events.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topic.order.created}")
    private String orderCreatedTopic;

    @Value("${kafka.topic.shipping.create}")
    private String createShippingTopic;

    public void publishOrderCreatedEvent(final OrderCreatedEvent event) {
        try {
            kafkaTemplate.send(orderCreatedTopic, event);
            log.info("Published OrderCreatedEvent for order: {} to topic: {}",
                    event.getOrderId(), orderCreatedTopic);
        } catch (Exception e) {
            log.error("Failed to publish OrderCreatedEvent for order: {}", event.getOrderId(), e);
            throw new RuntimeException("Failed to publish OrderCreatedEvent", e);
        }
    }

    public void publishCreateShippingEvent(final CreateShippingEvent createShippingEvent) {
        try {
            kafkaTemplate.send(createShippingTopic, createShippingEvent);
            log.info("Published CreateShippingEvent for order: {} to topic: {}",
                    createShippingEvent.getOrderId(), createShippingTopic);
        } catch (Exception e) {
            log.error("Failed to publish CreateShippingEvent for order: {}",
                    createShippingEvent.getOrderId(), e);
            throw new RuntimeException("Failed to publish CreateShippingEvent", e);
        }
    }
}
