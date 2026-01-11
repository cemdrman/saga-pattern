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
public class ShippingCreatedEvent implements Serializable {

    private Long orderId;
    private Long shippingId;
    private String shippingAddress;
    private ShippingStatus status;
    private String message;

    public enum ShippingStatus {
        CREATED, FAILED
    }
}

