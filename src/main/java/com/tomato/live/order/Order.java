package com.tomato.live.order;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

record Order(UUID id, UUID customerId, UUID restaurantId, UUID riderId, OrderStatus status,
             BigDecimal total, double deliveryLat, double deliveryLng, OffsetDateTime paidAt,
             String items, String address, String restaurant, Double pickupLat, Double pickupLng, String cartKey) {

    boolean matches(OrderRequests.Create request) {
        return restaurantId.equals(request.restaurantId())
                && total.compareTo(request.total()) == 0
                && deliveryLat == request.deliveryLat()
                && deliveryLng == request.deliveryLng()
                && java.util.Objects.equals(address, request.address())
                && java.util.Objects.equals(cartKey, request.cartKey());
    }
}
