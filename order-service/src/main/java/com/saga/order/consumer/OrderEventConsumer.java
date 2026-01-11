package com.saga.order.consumer;

import com.saga.common.events.InventoryReservedEvent;
import com.saga.common.events.OrderCancelledEvent;
import com.saga.common.events.OrderCompletedEvent;
import com.saga.common.events.PaymentProcessedEvent;
import com.saga.common.events.ShippingCreatedEvent;
import com.saga.order.model.Order;
import com.saga.order.service.OrderService;
import com.saga.order.service.SagaOrchestrator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderEventConsumer {

    private final OrderService orderService;
    private final SagaOrchestrator sagaOrchestrator;

    @KafkaListener(topics = "${kafka.topic.payment.processed}", groupId = "order-group")
    public void handlePaymentProcessed(PaymentProcessedEvent event) {
        log.info("Received PaymentProcessedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());
        try {
            sagaOrchestrator.handlePaymentProcessed(event);
            log.debug("Successfully processed PaymentProcessedEvent for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing PaymentProcessedEvent for order: {}", event.getOrderId(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "${kafka.topic.inventory.reserved}", groupId = "order-group")
    public void handleInventoryReserved(InventoryReservedEvent event) {
        log.info("Received InventoryReservedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());
        try {
            sagaOrchestrator.handleInventoryReserved(event);
            log.debug("Successfully processed InventoryReservedEvent for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing InventoryReservedEvent for order: {}", event.getOrderId(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "${kafka.topic.shipping.created}", groupId = "order-group")
    public void handleShippingCreated(ShippingCreatedEvent event) {
        log.info("Received ShippingCreatedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());
        try {
            sagaOrchestrator.handleShippingCreated(event);
            log.debug("Successfully processed ShippingCreatedEvent for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing ShippingCreatedEvent for order: {}", event.getOrderId(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "${kafka.topic.order.completed}", groupId = "order-group")
    public void handleOrderCompleted(OrderCompletedEvent event) {
        log.info("Received OrderCompletedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());
        try {
            sagaOrchestrator.handleOrderCompleted(event);

            final Order.OrderStatus orderStatus = event.getStatus() == OrderCompletedEvent.OrderStatus.COMPLETED
                    ? Order.OrderStatus.COMPLETED
                    : Order.OrderStatus.CANCELLED;

            orderService.updateOrderStatus(event.getOrderId(), orderStatus);
            log.info("Order status updated to {} for order: {}", orderStatus, event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing OrderCompletedEvent for order: {}", event.getOrderId(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "${kafka.topic.order.cancelled}", groupId = "order-group")
    public void handleOrderCancelled(OrderCancelledEvent event) {
        log.info("Received OrderCancelledEvent for order: {}, reason: {}",
                event.getOrderId(), event.getReason());
        try {
            orderService.updateOrderStatus(event.getOrderId(), Order.OrderStatus.CANCELLED);
            sagaOrchestrator.handleCompensationCompleted(event.getOrderId());
            log.info("Compensation completed for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing OrderCancelledEvent for order: {}", event.getOrderId(), e);
            throw e;
        }
    }
}
