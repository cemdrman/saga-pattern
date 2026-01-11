package com.saga.shipping.service;

import com.saga.common.events.CreateShippingEvent;
import com.saga.common.events.OrderCompletedEvent;
import com.saga.common.events.ShippingCreatedEvent;
import com.saga.shipping.model.Shipping;
import com.saga.shipping.producer.ShippingEventProducer;
import com.saga.shipping.repository.ShippingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ShippingService {

    private final ShippingRepository shippingRepository;
    private final ShippingEventProducer shippingEventProducer;

    @Transactional
    public void handleCreateShipping(CreateShippingEvent event) {
        log.info("Handling CreateShippingEvent for order: {}, address: {}",
                event.getOrderId(), event.getShippingAddress());

        // Idempotency check: if shipping already exists, skip
        if (shippingRepository.findByOrderId(event.getOrderId()).isPresent()) {
            log.info("Shipping already exists for orderId: {}, skipping creation", event.getOrderId());
            return;
        }

        createShipping(event.getOrderId(), event.getShippingAddress());
    }

    @Transactional
    public void createShipping(Long orderId, String shippingAddress) {
        log.info("Creating shipping for order: {}, address: {}", orderId, shippingAddress);

        Shipping shipping = new Shipping();
        shipping.setOrderId(orderId);
        shipping.setShippingAddress(shippingAddress);
        shipping.setStatus(Shipping.ShippingStatus.PENDING);

        shipping = shippingRepository.save(shipping);
        log.debug("Shipping record created: id={}, orderId={}", shipping.getId(), orderId);

        // Simulate shipping creation (in real scenario, integrate with shipping provider)
        boolean shippingSuccess = simulateShippingCreation(orderId);
        log.info("Shipping creation simulation result for order: {} - Success: {}", orderId, shippingSuccess);

        ShippingCreatedEvent createdEvent = buildShippingCreatedEvent(orderId, shipping, shippingAddress, shippingSuccess);

        shipping.setStatus(shippingSuccess ? Shipping.ShippingStatus.CREATED : Shipping.ShippingStatus.FAILED);
        shippingRepository.save(shipping);

        log.info("Shipping created for order: {}, shippingId: {}, status: {}",
                orderId, shipping.getId(), shipping.getStatus());

        // Publish ShippingCreatedEvent - this is critical for the orchestrator to mark saga as COMPLETED
        shippingEventProducer.publishShippingCreatedEvent(createdEvent);

        // If shipping created successfully, complete the order
        if (shippingSuccess) {
            OrderCompletedEvent completedEvent = new OrderCompletedEvent(
                    orderId,
                    OrderCompletedEvent.OrderStatus.COMPLETED,
                    "Order completed successfully"
            );
            shippingEventProducer.publishOrderCompletedEvent(completedEvent);
            log.info("OrderCompletedEvent published for order: {}", orderId);
        }
    }

    private boolean simulateShippingCreation(Long orderId) {
        // Simulate shipping creation logic
        // In real scenario, this would call a shipping provider API
        log.debug("Simulating shipping creation for order: {}", orderId);
        return true; // Always succeeds for demo
    }

    private ShippingCreatedEvent buildShippingCreatedEvent(
            Long orderId, Shipping shipping, String shippingAddress, boolean success) {
        return new ShippingCreatedEvent(
                orderId,
                shipping.getId(),
                shippingAddress,
                success ? ShippingCreatedEvent.ShippingStatus.CREATED : ShippingCreatedEvent.ShippingStatus.FAILED,
                success ? "Shipping created successfully" : "Shipping creation failed"
        );
    }

    @Transactional
    public void cancelShipping(Long orderId) {
        log.info("Cancelling shipping for order: {}", orderId);

        shippingRepository.findByOrderId(orderId).ifPresent(shipping -> {
            // Only cancel if shipping was created and not already cancelled
            if (shipping.getStatus() == Shipping.ShippingStatus.CREATED) {
                log.info("Cancelling shipping: shippingId={}, orderId={}", shipping.getId(), orderId);

                // Simulate shipping cancellation (in real scenario, call shipping provider API)
                shipping.setStatus(Shipping.ShippingStatus.CANCELLED);
                shippingRepository.save(shipping);

                log.info("Shipping cancelled successfully for order: {}, shippingId: {}",
                        orderId, shipping.getId());
            } else {
                log.warn("Cannot cancel shipping for order: {}, current status: {}",
                        orderId, shipping.getStatus());
            }
        });
    }
}


