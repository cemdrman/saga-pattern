package com.saga.payment.consumer;

import com.saga.common.events.OrderCancelledEvent;
import com.saga.common.events.OrderCreatedEvent;
import com.saga.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventConsumer {

    private final PaymentService paymentService;

    @KafkaListener(topics = "${kafka.topic.order.created}", groupId = "payment-group")
    public void handleOrderCreated(OrderCreatedEvent event) {
        log.info("Received OrderCreatedEvent for order: {}, amount: {}",
                event.getOrderId(), event.getTotalAmount());
        try {
            paymentService.processPayment(event);
            log.debug("Payment processing initiated for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing payment for order: {}", event.getOrderId(), e);
            throw e;
        }
    }

    @KafkaListener(topics = "${kafka.topic.order.cancelled}", groupId = "payment-group")
    public void handleOrderCancelled(OrderCancelledEvent event) {
        log.info("Received OrderCancelledEvent for order: {}, reason: {}, initiating refund",
                event.getOrderId(), event.getReason());
        try {
            paymentService.refundPayment(event.getOrderId());
            log.info("Refund processing initiated for order: {}", event.getOrderId());
        } catch (Exception e) {
            log.error("Error processing refund for order: {}", event.getOrderId(), e);
            throw e;
        }
    }
}
