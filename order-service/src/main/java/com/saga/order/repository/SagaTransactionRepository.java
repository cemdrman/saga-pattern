package com.saga.order.repository;

import com.saga.order.model.SagaTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SagaTransactionRepository extends JpaRepository<SagaTransaction, Long> {
    Optional<SagaTransaction> findByOrderId(Long orderId);
    List<SagaTransaction> findByStatus(SagaTransaction.SagaStatus status);
    List<SagaTransaction> findAllByOrderByStartedAtDesc();
}

