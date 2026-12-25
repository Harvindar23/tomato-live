package com.tomato.live.dispatch;

import com.tomato.live.auth.ActorRealm;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class DispatchRepository {
    private final JdbcClient jdbc;

    DispatchRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    DispatchOrder lockOrder(UUID order) {
        return jdbc.sql("""
                SELECT o.status, o.rider_id, a.latitude, a.longitude, a.realm
                FROM orders o JOIN actors a ON a.id = o.restaurant_id
                WHERE o.id = :id FOR UPDATE OF o
                """)
                .param("id", order).query((row, n) -> new DispatchOrder(row.getString("status"),
                        row.getObject("rider_id", UUID.class), row.getDouble("latitude"), row.getDouble("longitude"),
                        ActorRealm.valueOf(row.getString("realm"))))
                .single();
    }

    boolean reserve(UUID rider) {
        return jdbc.sql("""
                WITH candidate AS (
                    SELECT a.id FROM actors a JOIN rider_locations l ON l.rider_id = a.id
                    WHERE a.id = :id AND a.used_slots < a.capacity
                      AND l.last_seen_at > statement_timestamp() - INTERVAL '60 seconds'
                    FOR UPDATE OF a SKIP LOCKED
                )
                UPDATE actors a SET used_slots = used_slots + 1
                FROM candidate WHERE a.id = candidate.id AND a.used_slots < a.capacity
                RETURNING a.id
                """).param("id", rider).query(UUID.class).optional().isPresent();
    }

    void release(UUID rider) {
        int updated = jdbc.sql("UPDATE actors SET used_slots = used_slots - 1 WHERE id = :id AND used_slots > 0")
                .param("id", rider).update();
        if (updated != 1) {
            throw new IllegalStateException("Expected an occupied rider slot.");
        }
    }

    void assign(UUID order, UUID rider) {
        jdbc.sql("UPDATE orders SET rider_id = :rider WHERE id = :order")
                .param("order", order).param("rider", rider).update();
    }

    record DispatchOrder(String status, UUID riderId, double lat, double lng, ActorRealm realm) {
        boolean awaitingAssignment() {
            return "READY".equals(status) && riderId == null;
        }
    }
}
