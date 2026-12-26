package com.tomato.live.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.Map;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;

final class OrderRequests {
    private OrderRequests() {
    }

    record Create(
            @JsonProperty("restaurant_id") @NotNull UUID restaurantId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal total,
            @JsonProperty("delivery_lat") @NotNull @DecimalMin("-90") @DecimalMax("90") Double deliveryLat,
            @JsonProperty("delivery_lng") @NotNull @DecimalMin("-180") @DecimalMax("180") Double deliveryLng,
            @Size(max = 200) String address,
            @Size(max = 20) Map<@jakarta.validation.constraints.Pattern(regexp = "[a-z0-9-]{1,36}") String, @NotNull @Min(1) @Max(20) Integer> items) {
        String cartKey() {
            return items == null ? null : new java.util.TreeMap<>(items).toString();
        }
    }

    record Status(@NotNull OrderStatus status) {
    }
}
