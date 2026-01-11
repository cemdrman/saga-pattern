package com.saga.shipping.consumer;

import com.saga.common.events.CreateShippingEvent;
import com.saga.common.events.OrderCancelledEvent;
import com.saga.shipping.service.ShippingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ShippingEventConsumer {

    private final ShippingService shippingService;

    @KafkaListener(topics = "${kafka.topic.shipping.create}", groupId = "shipping-group")
    public void handleCreateShipping(CreateShippingEvent event) {
        log.info("Received CreateShippingEvent for order: {}, address: {}",
                event.getOrderId(), event.getShippingAddress());
        try {
            shippingService.handleCreateShipping(event);
            log.debug("Shipping creation processing completed for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing shipping creation for order: {}", event.getOrderId(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "${kafka.topic.order.cancelled}", groupId = "shipping-group")
    public void handleOrderCancelled(OrderCancelledEvent event) {
        log.info("Received OrderCancelledEvent for order: {}, reason: {}, cancelling shipping",
                event.getOrderId(), event.getReason());
        try {
            shippingService.cancelShipping(event.getOrderId());
            log.info("Shipping cancellation processing completed for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error cancelling shipping for order: {}", event.getOrderId(), e);
            throw e;
        }
    }
}
