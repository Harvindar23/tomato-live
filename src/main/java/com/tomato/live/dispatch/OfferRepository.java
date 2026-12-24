package com.tomato.live.dispatch;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class OfferRepository {
    private final JdbcClient jdbc;

    OfferRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    OffsetDateTime create(UUID order, UUID rider, int round) {
        return jdbc.sql("""
                INSERT INTO rider_offers (id, order_id, rider_id, dispatch_round, status, expires_at)
                VALUES (:id, :order, :rider, :round, 'PENDING', clock_timestamp() + INTERVAL '30 seconds')
                RETURNING expires_at
                """)
                .param("id", UUID.randomUUID()).param("order", order).param("rider", rider).param("round", round)
                .query(OffsetDateTime.class).single();
    }

    Optional<Pending> pending(UUID order) {
        return jdbc.sql("SELECT id, expires_at FROM rider_offers WHERE order_id = :order AND status = 'PENDING'")
                .param("order", order)
                .query((row, n) -> new Pending(row.getObject("id", UUID.class),
                        row.getObject("expires_at", OffsetDateTime.class))).optional();
    }

    Optional<UUID> expire(UUID offer) {
        return jdbc.sql("""
                UPDATE rider_offers SET status = 'EXPIRED'
                WHERE id = :id AND status = 'PENDING' AND expires_at <= clock_timestamp()
                RETURNING rider_id
                """).param("id", offer).query(UUID.class).optional();
    }

    List<UUID> triedRiders(UUID order, int round) {
        return jdbc.sql("SELECT rider_id FROM rider_offers WHERE order_id = :order AND dispatch_round = :round")
                .param("order", order).param("round", round).query(UUID.class).list();
    }

    List<OfferResponse> activeOffers(UUID rider) {
        return jdbc.sql("""
                SELECT id, order_id FROM rider_offers
                WHERE rider_id = :rider AND status = 'PENDING' AND expires_at > clock_timestamp()
                ORDER BY expires_at, id
                """)
                .param("rider", rider).query((row, n) ->
                        new OfferResponse(row.getObject("id", UUID.class), row.getObject("order_id", UUID.class))).list();
    }

    Optional<UUID> orderForOffer(UUID offer, UUID rider) {
        return jdbc.sql("SELECT order_id FROM rider_offers WHERE id = :offer AND rider_id = :rider")
                .param("offer", offer).param("rider", rider).query(UUID.class).optional();
    }

    boolean accept(UUID id) {
        return jdbc.sql("""
                UPDATE rider_offers SET status = 'ACCEPTED'
                WHERE id = :id AND status = 'PENDING' AND expires_at > clock_timestamp()
                """).param("id", id).update() == 1;
    }

    Optional<UUID> cancelPending(UUID order) {
        return jdbc.sql("""
                UPDATE rider_offers SET status = 'CANCELLED'
                WHERE order_id = :order AND status = 'PENDING' RETURNING rider_id
                """).param("order", order).query(UUID.class).optional();
    }

    record Pending(UUID id, OffsetDateTime expiresAt) {
    }
}
