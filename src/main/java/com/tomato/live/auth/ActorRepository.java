package com.tomato.live.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ActorRepository {
    private final JdbcClient jdbc;

    public ActorRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public boolean exists(UUID id, ActorRole role) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM actors WHERE id = :id AND role = :role)")
                .param("id", id).param("role", role.name()).query(Boolean.class).single();
    }

    public void insert(UUID id, ActorRole role, Integer capacity, Double latitude, Double longitude) {
        insert(id, role, capacity, latitude, longitude, ActorRealm.EVAL);
    }

    public Optional<ActorRealm> realm(UUID id) {
        return jdbc.sql("SELECT realm FROM actors WHERE id = :id").param("id", id)
                .query((row, n) -> ActorRealm.valueOf(row.getString("realm"))).optional();
    }

    public boolean isRestaurantFor(UUID restaurant, UUID customer) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM actors r JOIN actors c ON c.realm = r.realm
                WHERE r.id = :restaurant AND r.role = 'RESTAURANT' AND c.id = :customer)
                """).param("restaurant", restaurant).param("customer", customer).query(Boolean.class).single();
    }

    public void insert(UUID id, ActorRole role, Integer capacity, Double latitude, Double longitude, ActorRealm realm) {
        jdbc.sql("""
                INSERT INTO actors (id, role, capacity, latitude, longitude, realm)
                VALUES (:id, :role, :capacity, :latitude, :longitude, :realm)
                """)
                .param("id", id)
                .param("role", role.name())
                .param("capacity", capacity)
                .param("latitude", latitude)
                .param("longitude", longitude)
                .param("realm", realm.name())
                .update();
    }
}
