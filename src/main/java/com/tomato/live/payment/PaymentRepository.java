package com.tomato.live.payment;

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
        return jdbc.sql("SELECT status, total, paid_at FROM orders WHERE id = :id FOR UPDATE")
                .param("id", orderId)
                .query((row, n) -> new PayableOrder(row.getString("status"), row.getBigDecimal("total"),
                        row.getObject("paid_at", OffsetDateTime.class) != null))
                .optional();
    }

    boolean recordEvent(PaymentEvent event) {
        return jdbc.sql("""
                INSERT INTO payment_events (id, order_id, amount) VALUES (:id, :order, :amount)
                ON CONFLICT (id) DO NOTHING
                """)
                .param("id", event.id()).param("order", event.data().orderId()).param("amount", event.data().amount())
                .update() == 1;
    }

    void markPaid(UUID id) {
        jdbc.sql("UPDATE orders SET paid_at = CURRENT_TIMESTAMP WHERE id = :id").param("id", id).update();
    }

    record PayableOrder(String status, BigDecimal total, boolean paid) {
    }
}
