package com.tomato.live.dispatch;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class DispatchQueue {
    private final JdbcClient jdbc;

    DispatchQueue(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void enqueue(UUID orderId) {
        jdbc.sql("INSERT INTO dispatch_jobs (order_id) VALUES (:id) ON CONFLICT DO NOTHING")
                .param("id", orderId).update();
    }

    Optional<Job> claim() {
        return jdbc.sql("""
                SELECT order_id, round FROM dispatch_jobs WHERE due_at <= statement_timestamp()
                ORDER BY due_at, order_id LIMIT 1 FOR UPDATE SKIP LOCKED
                """).query((row, n) -> new Job(row.getObject("order_id", UUID.class), row.getInt("round"))).optional();
    }

    void waitUntil(UUID orderId, OffsetDateTime expiresAt) {
        jdbc.sql("UPDATE dispatch_jobs SET due_at = :expires WHERE order_id = :id")
                .param("id", orderId).param("expires", expiresAt).update();
    }

    void retry(UUID orderId, boolean advanceRound) {
        jdbc.sql("""
                UPDATE dispatch_jobs
                SET due_at = clock_timestamp() + INTERVAL '1 second', round = round + :increment
                WHERE order_id = :id
                """)
                .param("id", orderId).param("increment", advanceRound ? 1 : 0).update();
    }

    void remove(UUID orderId) {
        jdbc.sql("DELETE FROM dispatch_jobs WHERE order_id = :id").param("id", orderId).update();
    }

    record Job(UUID orderId, int round) {
    }
}
