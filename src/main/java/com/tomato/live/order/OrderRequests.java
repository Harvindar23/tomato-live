package com.tomato.live.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

final class OrderRequests {
    private OrderRequests() {
    }

    record Create(
            @JsonProperty("restaurant_id") @NotNull UUID restaurantId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal total,
            @JsonProperty("delivery_lat") @NotNull @DecimalMin("-90") @DecimalMax("90") Double deliveryLat,
            @JsonProperty("delivery_lng") @NotNull @DecimalMin("-180") @DecimalMax("180") Double deliveryLng) {
    }

    record Status(@NotNull OrderStatus status) {
    }
}
