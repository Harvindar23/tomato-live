package com.tomato.live.order;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class MenuRepository {
    private final JdbcClient jdbc;

    MenuRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<Menu.Dish> list(UUID restaurant, boolean includeUnavailable, boolean lock) {
        return jdbc.sql("""
                SELECT id, name, price, available FROM menu_items
                WHERE restaurant_id = :restaurant AND (available OR :all)
                ORDER BY name
                """ + (lock ? " FOR SHARE" : ""))
                .param("restaurant", restaurant).param("all", includeUnavailable)
                .query(Menu.Dish.class).list();
    }

    void add(UUID restaurant, String id, Menu.Input dish) {
        jdbc.sql("""
                INSERT INTO menu_items (restaurant_id, id, name, price, available)
                VALUES (:restaurant, :id, :name, :price, :available)
                """).param("restaurant", restaurant).param("id", id).param("name", dish.name().strip())
                .param("price", dish.price()).param("available", dish.available()).update();
    }

    boolean update(UUID restaurant, String id, Menu.Input dish) {
        return jdbc.sql("""
                UPDATE menu_items SET name = :name, price = :price, available = :available
                WHERE restaurant_id = :restaurant AND id = :id
                """).param("restaurant", restaurant).param("id", id).param("name", dish.name().strip())
                .param("price", dish.price()).param("available", dish.available()).update() == 1;
    }
}
