package com.tomato.live.support;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class SupportFactsRepository {
    private final JdbcClient jdbc;

    SupportFactsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Facts find(UUID orderId) {
        return jdbc.sql("""
                SELECT o.paid_at IS NOT NULL AS paid,
                       (SELECT COUNT(*) FROM rider_offers f WHERE f.order_id = o.id AND f.status = 'EXPIRED') AS expired
                FROM orders o WHERE o.id = :id
                """).param("id", orderId).query((row, n) ->
                new Facts(row.getBoolean("paid"), row.getLong("expired"))).single();
    }

    record Facts(boolean paid, long expiredOffers) {
    }
}
