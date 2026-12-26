package com.tomato.live.order;

import com.tomato.live.auth.ActorIdentity;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class OrderRepository {
    private static final String COLUMNS = """
            id, customer_id, restaurant_id, rider_id, status,
            total, delivery_latitude, delivery_longitude, paid_at, cart_key, items_text, delivery_address,
            (SELECT display_name FROM account_credentials WHERE actor_id = orders.restaurant_id) AS restaurant,
            (SELECT latitude FROM actors WHERE id = orders.restaurant_id) AS pickup_lat,
            (SELECT longitude FROM actors WHERE id = orders.restaurant_id) AS pickup_lng
            """;
    private final JdbcClient jdbc;

    OrderRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Order> insert(UUID customer, String key, OrderRequests.Create request, String ticket) {
        return jdbc.sql("""
                INSERT INTO orders (id, customer_id, restaurant_id, idempotency_key, total,
                                    delivery_latitude, delivery_longitude, cart_key, items_text, delivery_address)
                VALUES (:id, :customer, :restaurant, :key, :total, :lat, :lng, :cart, :items, :address)
                ON CONFLICT (customer_id, idempotency_key) DO NOTHING
                RETURNING
                """ + COLUMNS)
                .param("id", UUID.randomUUID())
                .param("customer", customer)
                .param("restaurant", request.restaurantId())
                .param("key", key)
                .param("total", request.total())
                .param("cart", request.cartKey())
                .param("items", ticket)
                .param("address", request.address())
                .param("lat", request.deliveryLat())
                .param("lng", request.deliveryLng())
                .query(this::readOrder).optional();
    }

    Optional<Order> findByKey(UUID customer, String key) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM orders WHERE customer_id = :customer AND idempotency_key = :key")
                .param("customer", customer).param("key", key).query(this::readOrder).optional();
    }

    Optional<Order> findById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM orders WHERE id = :id")
                .param("id", id).query(this::readOrder).optional();
    }

    List<Order> list(ActorIdentity actor) {
        String filter = switch (actor.role()) {
            case CUSTOMER -> "customer_id = :actor";
            case RESTAURANT -> "restaurant_id = :actor";
            case RIDER -> "rider_id = :actor";
            case ADMIN -> "customer_id IN (SELECT id FROM actors WHERE realm = (SELECT realm FROM actors WHERE id = :actor))";
        };
        return jdbc.sql("SELECT " + COLUMNS + " FROM orders WHERE " + filter + """
                 ORDER BY (status IN ('DELIVERED', 'CANCELLED')), created_at DESC, id LIMIT 100
                """).param("actor", actor.id()).query(this::readOrder).list();
    }

    Optional<Order> lockById(UUID id) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM orders WHERE id = :id FOR UPDATE")
                .param("id", id).query(this::readOrder).optional();
    }

    Order setStatus(UUID id, OrderStatus status) {
        return jdbc.sql("UPDATE orders SET status = :status WHERE id = :id RETURNING " + COLUMNS)
                .param("id", id).param("status", status.name()).query(this::readOrder).single();
    }

    void appendStatus(UUID id, OrderStatus status, UUID actorId) {
        jdbc.sql("INSERT INTO order_status_history (order_id, status, actor_id) VALUES (:id, :status, :actor)")
                .param("id", id).param("status", status.name()).param("actor", actorId).update();
    }

    private Order readOrder(ResultSet row, int rowNumber) throws SQLException {
        return new Order(row.getObject("id", UUID.class), row.getObject("customer_id", UUID.class),
                row.getObject("restaurant_id", UUID.class), row.getObject("rider_id", UUID.class),
                OrderStatus.valueOf(row.getString("status")), row.getBigDecimal("total"),
                row.getDouble("delivery_latitude"), row.getDouble("delivery_longitude"),
                row.getObject("paid_at", OffsetDateTime.class), row.getString("items_text"),
                row.getString("delivery_address"), row.getString("restaurant"),
                row.getObject("pickup_lat", Double.class), row.getObject("pickup_lng", Double.class), row.getString("cart_key"));
    }
}
