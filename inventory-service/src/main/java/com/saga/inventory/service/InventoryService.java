package com.saga.inventory.service;

import com.saga.common.events.InventoryReservedEvent;
import com.saga.common.events.OrderCreatedEvent;
import com.saga.inventory.model.Product;
import com.saga.inventory.model.Reservation;
import com.saga.inventory.producer.InventoryEventProducer;
import com.saga.inventory.repository.ProductRepository;
import com.saga.inventory.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final ProductRepository productRepository;
    private final ReservationRepository reservationRepository;
    private final InventoryEventProducer inventoryEventProducer;

    @Transactional
    public void reserveInventory(OrderCreatedEvent event) {
        log.info("Processing inventory reservation for order: {}", event.getOrderId());

        try {
            List<Reservation> existingReservations = reservationRepository.findByOrderId(event.getOrderId());

            if (!existingReservations.isEmpty() &&
                    existingReservations.stream().anyMatch(r -> Reservation.ReservationStatus.RESERVED.equals(r.getStatus()))) {
                log.info("Reservations already exist for order: {}, publishing RESERVED event", event.getOrderId());
                // If reservations already exist, publish a RESERVED event to update orchestrator
                List<InventoryReservedEvent.ReservedItem> existingItems = existingReservations.stream()
                        .filter(r -> Reservation.ReservationStatus.RESERVED.equals(r.getStatus()))
                        .map(r -> new InventoryReservedEvent.ReservedItem(r.getProductId(), r.getQuantity()))
                        .toList();

                InventoryReservedEvent existingEvent = new InventoryReservedEvent(
                        event.getOrderId(),
                        existingItems,
                        InventoryReservedEvent.ReservationStatus.RESERVED,
                        "Inventory already reserved"
                );
                inventoryEventProducer.publish(existingEvent);
                return;
            }

            List<InventoryReservedEvent.ReservedItem> reservedItems = new ArrayList<>();
            boolean allReserved = true;
            String failureMessage = "";

            for (OrderCreatedEvent.OrderItem item : event.getItems()) {
                log.info("Processing item: productId={}, quantity={}", item.getProductId(), item.getQuantity());

                Product product = productRepository.findById(item.getProductId()).orElse(null);

                if (product == null) {
                    log.error("Product not found: productId={}", item.getProductId());
                    allReserved = false;
                    failureMessage = "Product not found: " + item.getProductId();
                    break;
                }

                log.info("Found product: id={}, name={}, availableQuantity={}",
                        product.getId(), product.getName(), product.getQuantity());

                if (product.getQuantity() < item.getQuantity()) {
                    log.error("Insufficient inventory: productId={}, available={}, requested={}",
                            item.getProductId(), product.getQuantity(), item.getQuantity());
                    allReserved = false;
                    failureMessage = "Insufficient inventory for product: " + item.getProductId() +
                            " (available: " + product.getQuantity() + ", requested: " + item.getQuantity() + ")";
                    break;
                }

                product.setQuantity(product.getQuantity() - item.getQuantity());
                productRepository.save(product);
                log.info("Updated product quantity: productId={}, newQuantity={}",
                        product.getId(), product.getQuantity());

                reservationRepository.save(getReservation(event, item));
                log.info("Created reservation for order: {}, productId: {}, quantity: {}",
                        event.getOrderId(), item.getProductId(), item.getQuantity());

                reservedItems.add(new InventoryReservedEvent.ReservedItem(
                        item.getProductId(),
                        item.getQuantity()
                ));
            }

            InventoryReservedEvent reservedEvent;
            if (allReserved) {
                reservedEvent = new InventoryReservedEvent(
                        event.getOrderId(),
                        reservedItems,
                        InventoryReservedEvent.ReservationStatus.RESERVED,
                        "Inventory reserved successfully"
                );
                log.info("Inventory reservation successful for order: {}", event.getOrderId());
            } else {
                log.error("Inventory reservation failed for order: {}, reason: {}",
                        event.getOrderId(), failureMessage);
                releaseReservations(event.getOrderId());

                reservedEvent = new InventoryReservedEvent(
                        event.getOrderId(),
                        new ArrayList<>(),
                        InventoryReservedEvent.ReservationStatus.FAILED,
                        failureMessage
                );
            }

            log.info("Publishing InventoryReservedEvent for order: {}, status: {}",
                    event.getOrderId(), reservedEvent.getStatus());
            inventoryEventProducer.publish(reservedEvent);
            log.info("Successfully published InventoryReservedEvent for order: {}", event.getOrderId());

        } catch (Exception e) {
            log.error("Error processing inventory reservation for order: {}", event.getOrderId(), e);
            // Publish failure event even on exception
            InventoryReservedEvent failureEvent = new InventoryReservedEvent(
                    event.getOrderId(),
                    new ArrayList<>(),
                    InventoryReservedEvent.ReservationStatus.FAILED,
                    "Error processing inventory reservation: " + e.getMessage()
            );
            inventoryEventProducer.publish(failureEvent);
            throw e; // Re-throw to trigger transaction rollback if needed
        }
    }

    private Reservation getReservation(final OrderCreatedEvent event, final OrderCreatedEvent.OrderItem item) {
        Reservation reservation = new Reservation();
        reservation.setOrderId(event.getOrderId());
        reservation.setProductId(item.getProductId());
        reservation.setQuantity(item.getQuantity());
        reservation.setStatus(Reservation.ReservationStatus.RESERVED);
        return reservation;
    }

    @Transactional
    public void releaseReservations(Long orderId) {
        log.info("Releasing reservations for order: {}", orderId);

        List<Reservation> reservations = reservationRepository.findByOrderId(orderId);
        log.debug("Found {} reservations for order: {}", reservations.size(), orderId);

        int releasedCount = 0;
        for (Reservation reservation : reservations) {
            if (reservation.getStatus() == Reservation.ReservationStatus.RESERVED) {
                Product product = productRepository.findById(reservation.getProductId()).orElse(null);
                if (product != null) {
                    int previousQuantity = product.getQuantity();
                    product.setQuantity(product.getQuantity() + reservation.getQuantity());
                    productRepository.save(product);
                    log.debug("Restored inventory for product: {} - previous: {}, restored: {}, new: {}",
                            product.getId(), previousQuantity, reservation.getQuantity(), product.getQuantity());
                } else {
                    log.warn("Product not found for reservation: productId={}", reservation.getProductId());
                }

                reservation.setStatus(Reservation.ReservationStatus.RELEASED);
                reservationRepository.save(reservation);
                releasedCount++;
            }
        }

        log.info("Released {} reservations for order: {}", releasedCount, orderId);
    }
}

