package com.saga.common.events;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class OrderCompletedEvent implements Serializable {

    private Long orderId;
    private OrderStatus status;
    private String message;

    public enum OrderStatus {
        COMPLETED, CANCELLED
    }
}

