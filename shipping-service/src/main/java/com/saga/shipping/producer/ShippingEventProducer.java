package com.saga.shipping.producer;

import com.saga.common.events.OrderCompletedEvent;
import com.saga.common.events.ShippingCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShippingEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topic.shipping.created}")
    private String shippingCreatedTopic;

    @Value("${kafka.topic.order.completed}")
    private String orderCompletedTopic;

    public void publishShippingCreatedEvent(final ShippingCreatedEvent event) {
        try {
            kafkaTemplate.send(shippingCreatedTopic, event);
            log.info("Published ShippingCreatedEvent for order: {}, status: {} to topic: {}",
                    event.getOrderId(), event.getStatus(), shippingCreatedTopic);
        } catch (Exception e) {
            log.error("Failed to publish ShippingCreatedEvent for order: {}", event.getOrderId(), e);
            throw new RuntimeException("Failed to publish ShippingCreatedEvent", e);
        }
    }

    public void publishOrderCompletedEvent(final OrderCompletedEvent completedEvent) {
        try {
            kafkaTemplate.send(orderCompletedTopic, completedEvent);
            log.info("Published OrderCompletedEvent for order: {} to topic: {}",
                    completedEvent.getOrderId(), orderCompletedTopic);
        } catch (Exception e) {
            log.error("Failed to publish OrderCompletedEvent for order: {}",
                    completedEvent.getOrderId(), e);
            throw new RuntimeException("Failed to publish OrderCompletedEvent", e);
        }
    }
}
