package com.tomato.live.rider;

import com.tomato.live.auth.ActorRealm;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class RiderLocationRepository {
    private final JdbcClient jdbc;

    public RiderLocationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean record(UUID riderId, RiderLocationRequest point) {
        return jdbc.sql("""
                INSERT INTO rider_locations (rider_id, position, last_seen_at)
                SELECT id, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326), clock_timestamp()
                FROM actors WHERE id = :id AND role = 'RIDER'
                ON CONFLICT (rider_id) DO UPDATE
                SET position = EXCLUDED.position, last_seen_at = EXCLUDED.last_seen_at
                WHERE rider_locations.last_seen_at <= EXCLUDED.last_seen_at
                RETURNING rider_id
                """)
                .param("id", riderId).param("lat", point.lat()).param("lng", point.lng())
                .query(UUID.class).optional().isPresent();
    }

    public List<UUID> nearestOnlineRiders(double lat, double lng, int radiusMeters, ActorRealm realm) {
        return jdbc.sql("""
                SELECT rider_id
                FROM rider_locations
                JOIN actors ON actors.id = rider_id
                CROSS JOIN (SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography AS pickup) point
                WHERE last_seen_at > statement_timestamp() - INTERVAL '60 seconds'
                  AND actors.used_slots < actors.capacity
                  AND actors.realm = :realm
                  AND ST_DWithin(position, pickup, :radius)
                ORDER BY ST_Distance(position, pickup), rider_id
                """)
                .param("lat", lat).param("lng", lng).param("radius", radiusMeters)
                .param("realm", realm.name())
                .query(UUID.class).list();
    }
}
