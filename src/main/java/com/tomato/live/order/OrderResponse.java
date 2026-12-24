package com.tomato.live.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.UUID;

record OrderResponse(UUID id, OrderStatus status, BigDecimal total,
                     @JsonProperty("restaurant_id") UUID restaurantId,
                     @JsonProperty("rider_id") UUID riderId,
                     @JsonProperty("payment_status") String paymentStatus) {
    static OrderResponse from(Order order) {
        return new OrderResponse(order.id(), order.status(), order.total(), order.restaurantId(), order.riderId(),
                order.paidAt() == null ? "PENDING" : "SUCCEEDED");
    }
}
