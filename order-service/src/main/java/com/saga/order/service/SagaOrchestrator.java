package com.saga.order.service;

import com.saga.common.events.CreateShippingEvent;
import com.saga.common.events.InventoryReservedEvent;
import com.saga.common.events.OrderCancelledEvent;
import com.saga.common.events.OrderCompletedEvent;
import com.saga.common.events.OrderCreatedEvent;
import com.saga.common.events.PaymentProcessedEvent;
import com.saga.common.events.ShippingCreatedEvent;
import com.saga.order.model.Order;
import com.saga.order.model.SagaStep;
import com.saga.order.model.SagaTransaction;
import com.saga.order.model.enums.SagaStepStatus;
import com.saga.order.model.enums.StepStatus;
import com.saga.order.producer.OrderEventProducer;
import com.saga.order.repository.OrderRepository;
import com.saga.order.repository.SagaTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class SagaOrchestrator {

    private final SagaTransactionRepository sagaTransactionRepository;
    private final OrderRepository orderRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final OrderEventProducer orderEventProducer;

    @Value("${kafka.topic.order.cancelled}")
    private String orderCancelledTopic;

    @Transactional
    public SagaTransaction startSaga(Long orderId) {
        log.info("Starting saga for order: {}", orderId);

        SagaTransaction saga = new SagaTransaction();
        saga.setOrderId(orderId);
        saga.setStatus(SagaTransaction.SagaStatus.PENDING);
        saga.setCurrentStep("INITIATED");

        // Create initial step
        SagaStep initStep = createStep(saga, SagaStepStatus.INITIATE_ORDER, "order-service", StepStatus.COMPLETED);
        saga.getSteps().add(initStep);

        SagaTransaction savedSaga = sagaTransactionRepository.save(saga);
        log.info("Saga started successfully for order: {}, sagaId: {}", orderId, savedSaga.getId());
        return savedSaga;
    }

    @Transactional
    public void handleOrderCreated(OrderCreatedEvent event) {
        log.info("Handling OrderCreatedEvent for order: {}", event.getOrderId());

        SagaTransaction saga = this.startSaga(event.getOrderId());

        saga.setStatus(SagaTransaction.SagaStatus.IN_PROGRESS);
        saga.setCurrentStep("PROCESSING_PAYMENT_AND_INVENTORY");

        // Create steps for payment and inventory (parallel processing)
        SagaStep paymentStep = createStep(saga, SagaStepStatus.PROCESS_PAYMENT, "payment-service",
                StepStatus.IN_PROGRESS);
        SagaStep inventoryStep = createStep(saga, SagaStepStatus.RESERVE_INVENTORY, "inventory-service",
                StepStatus.IN_PROGRESS);

        saga.getSteps().add(paymentStep);
        saga.getSteps().add(inventoryStep);

        sagaTransactionRepository.save(saga);
        log.info("Saga steps created for order: {} - Payment: {}, Inventory: {}",
                event.getOrderId(), paymentStep.getStatus(), inventoryStep.getStatus());

        orderEventProducer.publishOrderCreatedEvent(event);
        log.info("OrderCreatedEvent published for order: {}", event.getOrderId());
    }

    @Transactional
    public void handlePaymentProcessed(PaymentProcessedEvent event) {
        log.info("Handling PaymentProcessedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());

        SagaTransaction saga = sagaTransactionRepository.findByOrderId(event.getOrderId())
                .orElseThrow(() -> {
                    log.error("Saga transaction not found for order: {}", event.getOrderId());
                    return new RuntimeException("Saga transaction not found for order: " + event.getOrderId());
                });

        log.debug("Found saga transaction: id={}, status={}", saga.getId(), saga.getStatus());

        SagaStep paymentStep = findStep(saga, SagaStepStatus.PROCESS_PAYMENT);
        if (paymentStep == null) {
            log.error("PROCESS_PAYMENT step not found in saga for order: {}", event.getOrderId());
            throw new IllegalStateException("PROCESS_PAYMENT step not found for order: " + event.getOrderId());
        }

        if (event.getStatus() == PaymentProcessedEvent.PaymentStatus.SUCCESS) {
            log.info("Payment processed successfully for order: {}", event.getOrderId());
            paymentStep.setStatus(StepStatus.COMPLETED);
            saga.setUpdatedAt(LocalDateTime.now());
        } else {
            log.error("Payment processing failed for order: {}, reason: {}",
                    event.getOrderId(), event.getMessage());
            paymentStep.setStatus(StepStatus.FAILED);
            paymentStep.setErrorMessage(event.getMessage());
            saga.setStatus(SagaTransaction.SagaStatus.COMPENSATING);
            saga.setFailureReason("Payment processing failed: " + event.getMessage());
            saga.setCurrentStep("COMPENSATING");
            triggerCompensation(saga);
        }

        sagaTransactionRepository.save(saga);
        log.debug("Saga transaction saved for order: {}", event.getOrderId());

        checkAndProceedToShipping(saga);
    }

    @Transactional
    public void handleInventoryReserved(InventoryReservedEvent event) {
        log.info("Handling InventoryReservedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());

        SagaTransaction saga = sagaTransactionRepository.findByOrderId(event.getOrderId())
                .orElseThrow(() -> {
                    log.error("Saga transaction not found for order: {}", event.getOrderId());
                    return new RuntimeException("Saga transaction not found for order: " + event.getOrderId());
                });

        log.info("Found saga transaction: id={}, status={}, orderId={}",
                saga.getId(), saga.getStatus(), saga.getOrderId());

        SagaStep inventoryStep = findStep(saga, SagaStepStatus.RESERVE_INVENTORY);
        if (inventoryStep == null) {
            log.error("RESERVE_INVENTORY step not found in saga for order: {}", event.getOrderId());
            // Create the step if it doesn't exist (shouldn't happen, but handle gracefully)
            inventoryStep = createStep(saga, SagaStepStatus.RESERVE_INVENTORY, "inventory-service",
                    StepStatus.IN_PROGRESS);
            saga.getSteps().add(inventoryStep);
        }

        log.info("Found inventory step: stepName={}, currentStatus={}",
                inventoryStep.getStepName(), inventoryStep.getStatus());

        if (event.getStatus() == InventoryReservedEvent.ReservationStatus.RESERVED) {
            log.info("Marking inventory step as COMPLETED for order: {}", event.getOrderId());
            inventoryStep.setStatus(StepStatus.COMPLETED);
            saga.setUpdatedAt(LocalDateTime.now());
        } else {
            log.error("Inventory reservation failed for order: {}, reason: {}",
                    event.getOrderId(), event.getMessage());
            inventoryStep.setStatus(StepStatus.FAILED);
            inventoryStep.setErrorMessage(event.getMessage());
            saga.setStatus(SagaTransaction.SagaStatus.COMPENSATING);
            saga.setFailureReason("Inventory reservation failed: " + event.getMessage());
            saga.setCurrentStep("COMPENSATING");
            triggerCompensation(saga);
        }

        log.info("Checking if we can proceed to shipping for order: {}", event.getOrderId());
        checkAndProceedToShipping(saga);

        sagaTransactionRepository.save(saga);
        log.info("Saved saga transaction for order: {}, inventory step status: {}",
                event.getOrderId(), inventoryStep.getStatus());
    }

    @Transactional
    public void handleShippingCreated(ShippingCreatedEvent event) {
        log.info("Handling ShippingCreatedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());

        SagaTransaction saga = sagaTransactionRepository.findByOrderId(event.getOrderId())
                .orElseThrow(() -> {
                    log.error("Saga transaction not found for order: {}", event.getOrderId());
                    return new RuntimeException("Saga transaction not found for order: " + event.getOrderId());
                });

        SagaStep shippingStep = findStep(saga, SagaStepStatus.CREATE_SHIPPING);
        if (shippingStep == null) {
            log.warn("CREATE_SHIPPING step not found, creating it for order: {}", event.getOrderId());
            shippingStep = createStep(saga, SagaStepStatus.CREATE_SHIPPING, "shipping-service", StepStatus.IN_PROGRESS);
            saga.getSteps().add(shippingStep);
        }

        if (event.getStatus() == ShippingCreatedEvent.ShippingStatus.CREATED) {
            log.info("Shipping created successfully for order: {}", event.getOrderId());
            shippingStep.setStatus(StepStatus.COMPLETED);
            saga.setStatus(SagaTransaction.SagaStatus.COMPLETED);
            saga.setCurrentStep("COMPLETED");
            saga.setCompletedAt(LocalDateTime.now());
            log.info("Saga completed successfully for order: {}", event.getOrderId());
        } else {
            log.error("Shipping creation failed for order: {}, reason: {}",
                    event.getOrderId(), event.getMessage());
            shippingStep.setStatus(StepStatus.FAILED);
            shippingStep.setErrorMessage(event.getMessage());
            saga.setStatus(SagaTransaction.SagaStatus.COMPENSATING);
            saga.setFailureReason("Shipping creation failed: " + event.getMessage());
            saga.setCurrentStep("COMPENSATING");
            triggerCompensation(saga);
        }

        sagaTransactionRepository.save(saga);
        log.debug("Saga transaction saved for order: {}", event.getOrderId());
    }

    @Transactional
    public void handleOrderCompleted(OrderCompletedEvent event) {
        log.info("Handling OrderCompletedEvent for order: {}, status: {}",
                event.getOrderId(), event.getStatus());

        SagaTransaction saga = sagaTransactionRepository.findByOrderId(event.getOrderId())
                .orElseThrow(() -> {
                    log.error("Saga transaction not found for order: {}", event.getOrderId());
                    return new RuntimeException("Saga transaction not found for order: " + event.getOrderId());
                });

        if (event.getStatus() == OrderCompletedEvent.OrderStatus.COMPLETED) {
            log.info("Order completed successfully for order: {}", event.getOrderId());
            saga.setStatus(SagaTransaction.SagaStatus.COMPLETED);
            saga.setCurrentStep("COMPLETED");
            saga.setCompletedAt(LocalDateTime.now());
        } else {
            log.warn("Order completion failed for order: {}, triggering compensation", event.getOrderId());
            saga.setStatus(SagaTransaction.SagaStatus.COMPENSATING);
            saga.setCurrentStep("COMPENSATING");
            triggerCompensation(saga);
        }

        sagaTransactionRepository.save(saga);
        log.debug("Saga transaction saved for order: {}", event.getOrderId());
    }

    @Transactional
    public void handleCompensationCompleted(Long orderId) {
        log.info("Handling compensation completion for order: {}", orderId);

        SagaTransaction saga = sagaTransactionRepository.findByOrderId(orderId)
                .orElseThrow(() -> {
                    log.error("Saga transaction not found for order: {}", orderId);
                    return new RuntimeException("Saga transaction not found for order: " + orderId);
                });

        saga.setStatus(SagaTransaction.SagaStatus.COMPENSATED);
        saga.setCurrentStep("COMPENSATED");
        saga.setCompletedAt(LocalDateTime.now());

        // Mark all completed steps as compensated
        int compensatedSteps = 0;
        for (SagaStep step : saga.getSteps()) {
            if (StepStatus.COMPLETED.equals(step.getStatus())) {
                step.setStatus(StepStatus.COMPENSATED);
                compensatedSteps++;
            }
        }

        sagaTransactionRepository.save(saga);
        log.info("Compensation completed for order: {}, compensated {} steps", orderId, compensatedSteps);
    }

    private void checkAndProceedToShipping(SagaTransaction saga) {
        if (SagaTransaction.SagaStatus.COMPENSATING.equals(saga.getStatus())) {
            log.info("Saga is compensating, will not proceed to shipping for order: {}", saga.getOrderId());
            return;
        }

        SagaStep paymentStep = findStep(saga, SagaStepStatus.PROCESS_PAYMENT);
        SagaStep inventoryStep = findStep(saga, SagaStepStatus.RESERVE_INVENTORY);

        if (paymentStep == null || inventoryStep == null) {
            log.debug("Payment or inventory step not found yet for order: {}", saga.getOrderId());
            return;
        }

        boolean paymentCompleted = StepStatus.COMPLETED.equals(paymentStep.getStatus());
        boolean inventoryCompleted = StepStatus.COMPLETED.equals(inventoryStep.getStatus());

        log.debug("Checking shipping prerequisites for order: {} - Payment: {}, Inventory: {}",
                saga.getOrderId(), paymentCompleted, inventoryCompleted);

        if (paymentCompleted && inventoryCompleted) {
            // Both payment and inventory are completed, create shipping step and trigger
            // shipping
            SagaStep shippingStep = findStep(saga, SagaStepStatus.CREATE_SHIPPING);
            if (shippingStep == null) {
                log.info("Both payment and inventory completed for order: {}, triggering shipping creation",
                        saga.getOrderId());

                shippingStep = createStep(saga, SagaStepStatus.CREATE_SHIPPING, "shipping-service",
                        StepStatus.IN_PROGRESS);
                saga.getSteps().add(shippingStep);
                saga.setCurrentStep("CREATING_SHIPPING");

                sagaTransactionRepository.save(saga);

                CreateShippingEvent createShippingEvent = getCreateShippingEvent(saga);
                orderEventProducer.publishCreateShippingEvent(createShippingEvent);

                log.info("CreateShippingEvent published for order: {}", saga.getOrderId());
            } else {
                log.debug("Shipping step already exists for order: {}", saga.getOrderId());
            }
        }
    }

    private CreateShippingEvent getCreateShippingEvent(final SagaTransaction saga) {
        log.debug("Retrieving order details for shipping creation, orderId: {}", saga.getOrderId());

        Order order = orderRepository.findById(saga.getOrderId())
                .orElseThrow(() -> {
                    log.error("Order not found for saga: {}", saga.getOrderId());
                    return new RuntimeException("Order not found: " + saga.getOrderId());
                });

        return new CreateShippingEvent(saga.getOrderId(), order.getShippingAddress());
    }

    private void triggerCompensation(SagaTransaction saga) {
        log.warn("Triggering compensation for order: {}, reason: {}",
                saga.getOrderId(), saga.getFailureReason());

        OrderCancelledEvent cancelledEvent = new OrderCancelledEvent(
                saga.getOrderId(),
                saga.getFailureReason() != null ? saga.getFailureReason() : "Saga transaction failed");

        try {
            kafkaTemplate.send(orderCancelledTopic, cancelledEvent);
            log.info("OrderCancelledEvent published for order: {} to topic: {}",
                    saga.getOrderId(), orderCancelledTopic);
        } catch (Exception e) {
            log.error("Failed to publish OrderCancelledEvent for order: {}", saga.getOrderId(), e);
            throw new RuntimeException("Failed to trigger compensation", e);
        }
    }

    private SagaStep createStep(SagaTransaction saga, SagaStepStatus sagaStepStatus, String serviceName,
            StepStatus status) {
        log.debug("Creating saga step: {} for service: {} with status: {}", sagaStepStatus, serviceName, status);

        SagaStep step = new SagaStep();
        step.setStepName(sagaStepStatus);
        step.setServiceName(serviceName);
        step.setStatus(status);
        step.setSagaTransaction(saga);
        return step;
    }

    private SagaStep findStep(SagaTransaction saga, SagaStepStatus stepName) {
        return saga.getSteps()
                .stream()
                .filter(step -> step.getStepName().equals(stepName))
                .findFirst()
                .orElse(null);
    }
}
