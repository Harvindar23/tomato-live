package com.tomato.live.tracking;

import com.tomato.live.tracking.TrackingRepository.TrackingOrder;
import com.tomato.live.tracking.TrackingSnapshot.Point;
import org.springframework.stereotype.Component;

@Component
class EtaEstimator {
    private static final double EARTH_RADIUS_METERS = 6_371_000;
    private static final double ROAD_DISTANCE_FACTOR = 1.25;
    private static final double SPEED_METERS_PER_SECOND = 25.0 / 3.6;

    Long estimate(TrackingOrder order) {
        if ("DELIVERED".equals(order.status())) {
            return 0L;
        }
        if (order.rider() == null) {
            return null;
        }

        double distance = switch (order.status()) {
            case "READY" -> distance(order.rider(), order.pickup()) + distance(order.pickup(), order.dropoff());
            case "PICKED_UP" -> distance(order.rider(), order.dropoff());
            default -> throw new IllegalStateException("Unexpected status for tracked rider.");
        };
        return Math.round(distance * ROAD_DISTANCE_FACTOR / SPEED_METERS_PER_SECOND);
    }

    private double distance(Point from, Point to) {
        if (from == null || to == null) {
            return 0;
        }
        double latitude = Math.toRadians(to.lat() - from.lat());
        double longitude = Math.toRadians(to.lng() - from.lng());
        double a = Math.pow(Math.sin(latitude / 2), 2) + Math.cos(Math.toRadians(from.lat()))
                * Math.cos(Math.toRadians(to.lat())) * Math.pow(Math.sin(longitude / 2), 2);
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(Math.min(1, a)));
    }
}
