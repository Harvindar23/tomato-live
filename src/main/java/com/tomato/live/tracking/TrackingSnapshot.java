package com.tomato.live.tracking;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

public record TrackingSnapshot(
        @JsonProperty("order_id") UUID orderId,
        String status,
        @JsonProperty("rider_id") UUID riderId,
        Point rider,
        @JsonProperty("eta_seconds") Long etaSeconds) {
    public record Point(double lat, double lng) {
    }
}
