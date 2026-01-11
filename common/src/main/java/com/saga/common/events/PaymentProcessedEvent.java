package com.saga.common.events;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PaymentProcessedEvent implements Serializable {

    private Long orderId;
    private Long paymentId;
    private String userId;
    private BigDecimal amount;
    private PaymentStatus status;
    private String message;

    public enum PaymentStatus {
        SUCCESS, FAILED
    }
}

