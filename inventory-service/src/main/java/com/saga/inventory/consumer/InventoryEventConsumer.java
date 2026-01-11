package com.saga.inventory.consumer;

import com.saga.common.events.OrderCancelledEvent;
import com.saga.common.events.OrderCreatedEvent;
import com.saga.inventory.service.InventoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryEventConsumer {

    private final InventoryService inventoryService;

    @KafkaListener(topics = "${kafka.topic.order.created}", groupId = "inventory-group")
    public void handleOrderCreated(OrderCreatedEvent event) {
        log.info("Received OrderCreatedEvent for order: {}, items count: {}",
                event.getOrderId(), event.getItems().size());
        try {
            inventoryService.reserveInventory(event);
            log.debug("Inventory reservation processing completed for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing inventory reservation for order: {}", event.getOrderId(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "${kafka.topic.order.cancelled}", groupId = "inventory-group")
    public void handleOrderCancelled(OrderCancelledEvent event) {
        log.info("Received OrderCancelledEvent for order: {}, reason: {}",
                event.getOrderId(), event.getReason());
        try {
            inventoryService.releaseReservations(event.getOrderId());
            log.info("Reservations released for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error releasing reservations for order: {}", event.getOrderId(), e);
            throw e;
        }
    }
}
