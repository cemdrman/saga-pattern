package com.saga.common.events;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class InventoryReservedEvent implements Serializable {

    private Long orderId;
    private List<ReservedItem> items;
    private ReservationStatus status;
    private String message;

    public enum ReservationStatus {
        RESERVED, FAILED
    }

    public static class ReservedItem implements Serializable {
        private Long productId;
        private Integer quantity;

        public ReservedItem() {
        }

        public ReservedItem(Long productId, Integer quantity) {
            this.productId = productId;
            this.quantity = quantity;
        }

        public Long getProductId() {
            return productId;
        }

        public void setProductId(Long productId) {
            this.productId = productId;
        }

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }
    }
}

