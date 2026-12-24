package com.tomato.live.auth;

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
        jdbc.sql("""
                INSERT INTO actors (id, role, capacity, latitude, longitude)
                VALUES (:id, :role, :capacity, :latitude, :longitude)
                """)
                .param("id", id)
                .param("role", role.name())
                .param("capacity", capacity)
                .param("latitude", latitude)
                .param("longitude", longitude)
                .update();
    }
}
