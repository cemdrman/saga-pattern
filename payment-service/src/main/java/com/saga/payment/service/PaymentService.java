package com.saga.payment.service;

import com.saga.common.events.OrderCreatedEvent;
import com.saga.common.events.PaymentProcessedEvent;
import com.saga.payment.model.Payment;
import com.saga.payment.producer.PaymentEventProducer;
import com.saga.payment.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventProducer paymentEventProducer;

    private static final BigDecimal MAX_PAYMENT_AMOUNT = BigDecimal.valueOf(1000);

    @Transactional
    public void processPayment(OrderCreatedEvent event) {
        log.info("Processing payment for order: {}, amount: {}, userId: {}",
                event.getOrderId(), event.getTotalAmount(), event.getUserId());

        // Idempotency check: if payment already exists for this order, skip processing
        if (paymentRepository.findByOrderId(event.getOrderId()).isPresent()) {
            log.warn("Payment already exists for order: {}, skipping processing", event.getOrderId());
            return;
        }

        Payment payment = createPayment(event);
        paymentRepository.save(payment);
        log.debug("Payment record created: id={}, orderId={}", payment.getId(), payment.getOrderId());

        // Simulate payment processing (in real scenario, integrate with payment gateway)
        boolean paymentSuccess = simulatePaymentProcessing(event.getTotalAmount());
        log.info("Payment processing result for order: {} - Success: {}", event.getOrderId(), paymentSuccess);

        PaymentProcessedEvent processedEvent = buildPaymentProcessedEvent(event, payment, paymentSuccess);

        payment.setStatus(paymentSuccess ? Payment.PaymentStatus.SUCCESS : Payment.PaymentStatus.FAILED);
        paymentRepository.save(payment);

        log.info("Payment processed for order: {}, paymentId: {}, status: {}",
                event.getOrderId(), payment.getId(), payment.getStatus());

        paymentEventProducer.produce(processedEvent);
    }

    private Payment createPayment(final OrderCreatedEvent event) {
        Payment payment = new Payment();
        payment.setOrderId(event.getOrderId());
        payment.setUserId(event.getUserId());
        payment.setAmount(event.getTotalAmount());
        payment.setStatus(Payment.PaymentStatus.PENDING);
        return payment;
    }

    private PaymentProcessedEvent buildPaymentProcessedEvent(
            OrderCreatedEvent event, Payment payment, boolean success) {
        return new PaymentProcessedEvent(
                event.getOrderId(),
                payment.getId(),
                event.getUserId(),
                event.getTotalAmount(),
                success ? PaymentProcessedEvent.PaymentStatus.SUCCESS : PaymentProcessedEvent.PaymentStatus.FAILED,
                success ? "Payment processed successfully" : "Payment processing failed - amount exceeds limit"
        );
    }

    @Transactional
    public void refundPayment(Long orderId) {
        log.info("Processing refund for order: {}", orderId);

        paymentRepository.findByOrderId(orderId).ifPresent(payment -> {
            // Only refund if payment was successful and not already refunded
            if (payment.getStatus() == Payment.PaymentStatus.SUCCESS) {
                log.info("Refunding payment: paymentId={}, orderId={}, amount={}",
                        payment.getId(), orderId, payment.getAmount());

                // Simulate refund processing (in real scenario, call payment gateway)
                payment.setStatus(Payment.PaymentStatus.REFUNDED);
                paymentRepository.save(payment);

                log.info("Refund processed successfully for order: {}, paymentId: {}",
                        orderId, payment.getId());
            } else {
                log.warn("Cannot refund payment for order: {}, current status: {}",
                        orderId, payment.getStatus());
            }
        });
    }

    private boolean simulatePaymentProcessing(BigDecimal amount) {

        // this would call a payment gateway
        // For demo purposes, we'll fail if amount > 1000
        boolean success = amount.compareTo(MAX_PAYMENT_AMOUNT) <= 0;
        log.debug("Payment simulation result: amount={}, maxAllowed={}, success={}",
                amount, MAX_PAYMENT_AMOUNT, success);
        return success;
    }
}

