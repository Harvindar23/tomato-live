package com.tomato.live.auth;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class AccountRepository {
    private final JdbcClient jdbc;

    AccountRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Optional<Credential> credential(String username) {
        return jdbc.sql("""
                SELECT c.actor_id, c.display_name, c.password_hash, a.role, a.realm
                FROM account_credentials c JOIN actors a ON a.id = c.actor_id WHERE c.username = :username
                """).param("username", username).query((row, n) -> new Credential(
                row.getObject("actor_id", UUID.class), row.getString("display_name"), row.getString("password_hash"),
                ActorRole.valueOf(row.getString("role")), ActorRealm.valueOf(row.getString("realm")))).optional();
    }

    boolean insert(UUID actor, String username, String displayName, String passwordHash) {
        return jdbc.sql("""
                INSERT INTO account_credentials (actor_id, username, display_name, password_hash)
                VALUES (:id, :user, :name, :hash) ON CONFLICT (username) DO NOTHING
                """).param("id", actor).param("user", username).param("name", displayName).param("hash", passwordHash)
                .update() == 1;
    }

    void seedMenus() {
        jdbc.sql("""
                INSERT INTO menu_items (restaurant_id, id, name, price)
                SELECT c.actor_id, d.id, d.name, d.price
                FROM account_credentials c JOIN actors a ON a.id = c.actor_id
                JOIN (VALUES
                    ('demo-restaurant','paneer','Paneer tikka bowl',249),
                    ('demo-restaurant','biryani','Vegetable biryani',219),
                    ('demo-restaurant','dal','Dal makhani with rice',189),
                    ('demo-restaurant','lassi','Mango lassi',100),
                    ('demo-pizza','margherita','Margherita pizza',299),
                    ('demo-pizza','garlic','Garlic bread',119),
                    ('demo-dosa','dosa','Masala dosa',119),
                    ('demo-dosa','idli','Idli and vada',89),
                    ('demo-dosa','coffee','Filter coffee',49),
                    ('demo-pizza','lemon','Fresh lemonade',89)
                ) AS d(username,id,name,price) ON d.username = c.username
                WHERE a.realm = 'DEMO' AND a.role = 'RESTAURANT'
                ON CONFLICT DO NOTHING
                """).update();
    }

    List<Restaurant> restaurants(ActorRealm realm) {
        return jdbc.sql("""
                SELECT a.id, c.display_name FROM actors a JOIN account_credentials c ON c.actor_id = a.id
                WHERE a.role = 'RESTAURANT' AND a.realm = :realm ORDER BY c.display_name, a.id LIMIT 100
                """).param("realm", realm.name()).query((row, n) ->
                new Restaurant(row.getObject("id", UUID.class), row.getString("display_name"))).list();
    }

    record Credential(UUID id, String displayName, String passwordHash, ActorRole role, ActorRealm realm) {
    }

    record Restaurant(UUID id, String name) {
    }
}
