package com.tomato.live.payment;

import com.tomato.live.auth.ActorRealm;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PaymentRepository {
    private final JdbcClient jdbc;

    PaymentRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<PayableOrder> lockOrder(UUID orderId) {
        return jdbc.sql("""
                SELECT o.status, o.total, o.paid_at, o.customer_id, a.realm
                FROM orders o JOIN actors a ON a.id = o.customer_id WHERE o.id = :id FOR UPDATE OF o
                """)
                .param("id", orderId)
                .query((row, n) -> new PayableOrder(row.getString("status"), row.getBigDecimal("total"),
                        row.getObject("paid_at", OffsetDateTime.class) != null,
                        row.getObject("customer_id", UUID.class), ActorRealm.valueOf(row.getString("realm"))))
                .optional();
    }

    boolean recordEvent(PaymentEvent event, String source) {
        return jdbc.sql("""
                INSERT INTO payment_events (id, order_id, amount, source) VALUES (:id, :order, :amount, :source)
                ON CONFLICT (source, id) DO NOTHING
                """)
                .param("id", event.id()).param("order", event.data().orderId()).param("amount", event.data().amount())
                .param("source", source)
                .update() == 1;
    }

    void markPaid(UUID id) {
        jdbc.sql("UPDATE orders SET paid_at = CURRENT_TIMESTAMP WHERE id = :id").param("id", id).update();
    }

    record PayableOrder(String status, BigDecimal total, boolean paid, UUID customerId, ActorRealm realm) {
    }
}
