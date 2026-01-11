package com.saga.order.service;

import com.saga.common.events.OrderCreatedEvent;
import com.saga.order.dto.CreateOrderRequest;
import com.saga.order.model.Order;
import com.saga.order.model.OrderItem;
import com.saga.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final SagaOrchestrator sagaOrchestrator;

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        log.info("Creating order for user: {} with {} items",
                request.getUserId(), request.getItems().size());

        Order order = new Order();
        order.setUserId(request.getUserId());
        order.setShippingAddress(request.getShippingAddress());
        order.setStatus(Order.OrderStatus.PENDING);

        BigDecimal totalAmount = request.getItems().stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        order.setTotalAmount(totalAmount);
        log.debug("Calculated total amount: {} for order", totalAmount);

        final Order finalOrder = order;

        List<OrderItem> orderItems = request.getItems().stream()
                .map(itemDto -> {
                    OrderItem item = new OrderItem();
                    item.setProductId(itemDto.getProductId());
                    item.setQuantity(itemDto.getQuantity());
                    item.setPrice(itemDto.getPrice());
                    item.setOrder(finalOrder);
                    return item;
                })
                .collect(Collectors.toList());

        order.setItems(orderItems);

        order = orderRepository.save(order);
        log.info("Order saved with ID: {}", order.getId());

        OrderCreatedEvent orderCreatedEvent = getOrderCreatedEvent(order, orderItems);

        // Start saga orchestration
        sagaOrchestrator.handleOrderCreated(orderCreatedEvent);

        order.setStatus(Order.OrderStatus.PROCESSING);

        orderRepository.save(order);

        log.info("Order created successfully with ID: {}, status: {}", order.getId(), order.getStatus());
        return order;
    }

    private OrderCreatedEvent getOrderCreatedEvent(final Order order, final List<OrderItem> orderItems) {
        return new OrderCreatedEvent(
                order.getId(),
                order.getUserId(),
                orderItems
                        .stream()
                        .map(item -> new OrderCreatedEvent.OrderItem(
                                item.getProductId(),
                                item.getQuantity(),
                                item.getPrice()))
                        .collect(Collectors.toList()),
                order.getTotalAmount(),
                order.getShippingAddress()
        );
    }

    public Order getOrder(Long orderId) {
        log.debug("Retrieving order: {}", orderId);
        return orderRepository.findById(orderId)
                .orElseThrow(() -> {
                    log.error("Order not found: {}", orderId);
                    return new RuntimeException("Order not found: " + orderId);
                });
    }

    @Transactional
    public void updateOrderStatus(Long orderId, Order.OrderStatus status) {
        log.info("Updating order status for order: {} to {}", orderId, status);

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> {
                    log.error("Order not found: {}", orderId);
                    return new RuntimeException("Order not found: " + orderId);
                });

        Order.OrderStatus previousStatus = order.getStatus();
        order.setStatus(status);
        orderRepository.save(order);

        log.info("Order status updated for order: {} from {} to {}",
                orderId, previousStatus, status);
    }
}

