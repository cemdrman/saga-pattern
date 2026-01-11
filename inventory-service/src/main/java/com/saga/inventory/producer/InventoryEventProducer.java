package com.saga.inventory.producer;

import com.saga.common.events.InventoryReservedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${kafka.topic.inventory.reserved}")
    private String inventoryReservedTopic;

    public void publish(final InventoryReservedEvent reservedEvent) {
        try {
            kafkaTemplate.send(inventoryReservedTopic, reservedEvent);
            log.info("Published InventoryReservedEvent for order: {}, status: {} to topic: {}",
                    reservedEvent.getOrderId(), reservedEvent.getStatus(), inventoryReservedTopic);
        } catch (Exception e) {
            log.error("Failed to publish InventoryReservedEvent for order: {}",
                    reservedEvent.getOrderId(), e);
            throw new RuntimeException("Failed to publish InventoryReservedEvent", e);
        }
    }
}
