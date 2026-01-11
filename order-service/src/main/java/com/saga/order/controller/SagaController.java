package com.saga.order.controller;

import com.saga.order.dto.SagaTransactionView;
import com.saga.order.model.SagaTransaction;
import com.saga.order.repository.SagaTransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/api/sagas")
@RequiredArgsConstructor
public class SagaController {

    private final SagaTransactionRepository sagaTransactionRepository;

    @GetMapping
    public ResponseEntity<List<SagaTransactionView>> getAllSagas() {
        log.debug("Retrieving all saga transactions");

        List<SagaTransaction> sagas = sagaTransactionRepository.findAllByOrderByStartedAtDesc();
        List<SagaTransactionView> views = sagas.stream()
                .map(SagaTransactionView::new)
                .collect(Collectors.toList());

        log.info("Retrieved {} saga transactions", views.size());
        return ResponseEntity.ok(views);
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<SagaTransactionView> getSagaByOrderId(@PathVariable("orderId") Long orderId) {
        log.debug("Retrieving saga transaction for order: {}", orderId);

        Optional<SagaTransaction> saga = sagaTransactionRepository.findByOrderId(orderId);
        return saga.map(s -> {
                    log.debug("Found saga transaction: id={}, status={}", s.getId(), s.getStatus());
                    return ResponseEntity.ok(new SagaTransactionView(s));
                })
                .orElseGet(() -> {
                    log.warn("Saga transaction not found for order: {}", orderId);
                    return ResponseEntity.notFound().build();
                });
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<SagaTransactionView>> getSagasByStatus(@PathVariable String status) {
        log.debug("Retrieving saga transactions with status: {}", status);

        try {
            SagaTransaction.SagaStatus sagaStatus = SagaTransaction.SagaStatus.valueOf(status.toUpperCase());
            List<SagaTransaction> sagas = sagaTransactionRepository.findByStatus(sagaStatus);
            List<SagaTransactionView> views = sagas.stream()
                    .map(SagaTransactionView::new)
                    .collect(Collectors.toList());

            log.info("Retrieved {} saga transactions with status: {}", views.size(), status);
            return ResponseEntity.ok(views);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid saga status: {}", status);
            return ResponseEntity.badRequest().build();
        }
    }
}

