package com.tomato.live.tracking;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class TrackingRepository {
    private final JdbcClient jdbc;

    TrackingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<TrackingOrder> find(Set<UUID> ids) {
        return jdbc.sql("""
                SELECT o.id, o.customer_id, o.status, o.rider_id, o.delivery_latitude, o.delivery_longitude,
                       a.latitude AS pickup_lat, a.longitude AS pickup_lng,
                       ST_Y(l.position::geometry) AS rider_lat, ST_X(l.position::geometry) AS rider_lng
                FROM orders o JOIN actors a ON a.id = o.restaurant_id
                LEFT JOIN rider_locations l ON l.rider_id = o.rider_id
                    AND l.last_seen_at > statement_timestamp() - INTERVAL '60 seconds'
                    AND o.status IN ('READY', 'PICKED_UP')
                WHERE o.id IN (:ids)
                """)
                .param("ids", ids).query(this::readOrder).list();
    }

    private TrackingOrder readOrder(ResultSet row, int number) throws SQLException {
        return new TrackingOrder(row.getObject("id", UUID.class), row.getObject("customer_id", UUID.class),
                row.getString("status"), row.getObject("rider_id", UUID.class),
                point(row, "rider_lat", "rider_lng"), point(row, "pickup_lat", "pickup_lng"),
                point(row, "delivery_latitude", "delivery_longitude"));
    }

    private TrackingSnapshot.Point point(ResultSet row, String latitude, String longitude) throws SQLException {
        Double lat = row.getObject(latitude, Double.class);
        Double lng = row.getObject(longitude, Double.class);
        return lat == null || lng == null ? null : new TrackingSnapshot.Point(lat, lng);
    }

    record TrackingOrder(UUID id, UUID customerId, String status, UUID riderId, TrackingSnapshot.Point rider,
                         TrackingSnapshot.Point pickup, TrackingSnapshot.Point dropoff) {
    }
}
