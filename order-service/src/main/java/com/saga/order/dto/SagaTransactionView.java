package com.saga.order.dto;

import com.saga.order.model.SagaStep;
import com.saga.order.model.SagaTransaction;
import com.saga.order.model.enums.SagaStepStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Getter
@Setter
public class SagaTransactionView {

    private Long id;
    private Long orderId;
    private String status;
    private String currentStep;
    private String failureReason;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime updatedAt;
    private List<SagaStepView> steps;

    public SagaTransactionView(SagaTransaction saga) {
        this.id = saga.getId();
        this.orderId = saga.getOrderId();
        this.status = saga.getStatus().name();
        this.currentStep = saga.getCurrentStep();
        this.failureReason = saga.getFailureReason();
        this.startedAt = saga.getStartedAt();
        this.completedAt = saga.getCompletedAt();
        this.updatedAt = saga.getUpdatedAt();
        this.steps = saga.getSteps().stream()
                .map(SagaStepView::new)
                .collect(Collectors.toList());
    }

    @Getter
    @Setter
    public static class SagaStepView {

        private Long id;
        private SagaStepStatus stepName;
        private String serviceName;
        private String status;
        private String errorMessage;
        private LocalDateTime startedAt;
        private LocalDateTime completedAt;

        public SagaStepView(SagaStep step) {
            this.id = step.getId();
            this.stepName = step.getStepName();
            this.serviceName = step.getServiceName();
            this.status = step.getStatus().name();
            this.errorMessage = step.getErrorMessage();
            this.startedAt = step.getStartedAt();
            this.completedAt = step.getCompletedAt();
        }

    }
}