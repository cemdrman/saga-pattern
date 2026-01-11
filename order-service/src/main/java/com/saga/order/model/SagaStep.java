package com.saga.order.model;

import com.fasterxml.jackson.annotation.JsonBackReference;
import com.saga.order.model.enums.SagaStepStatus;
import com.saga.order.model.enums.StepStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "saga_steps")
public class SagaStep {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private SagaStepStatus stepName;
    private String serviceName;
    private StepStatus status;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "saga_transaction_id")
    @JsonBackReference
    private SagaTransaction sagaTransaction;

    @PrePersist
    protected void onCreate() {
        startedAt = LocalDateTime.now();
    }

}

