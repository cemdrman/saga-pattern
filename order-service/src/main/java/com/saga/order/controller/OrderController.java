package com.saga.order.controller;

import com.saga.order.dto.CreateOrderRequest;
import com.saga.order.model.Order;
import com.saga.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<Order> createOrder(@RequestBody CreateOrderRequest request) {
        log.info("Received order creation request for user: {} with {} items",
                request.getUserId(), request.getItems().size());

        try {
            Order order = orderService.createOrder(request);
            log.info("Order created successfully: orderId={}, status={}", order.getId(), order.getStatus());
            return ResponseEntity.status(HttpStatus.CREATED).body(order);
        } catch (Exception e) {
            log.error("Error creating order for user: {}", request.getUserId(), e);
            throw e;
        }
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<Order> getOrder(@PathVariable("orderId") Long orderId) {
        log.debug("Retrieving order: {}", orderId);

        try {
            Order order = orderService.getOrder(orderId);
            return ResponseEntity.ok(order);
        } catch (Exception e) {
            log.error("Error retrieving order: {}", orderId, e);
            throw e;
        }
    }
}

