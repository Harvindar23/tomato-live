package com.tomato.live.auth;

import com.tomato.live.common.ApiException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DeliveryArea {
    private static final int RADIUS_METRES = 7000;
    private static final String PICKUP = "ST_SetSRID(ST_MakePoint(a.longitude, a.latitude), 4326)::geography";
    private static final String DROP = "ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography";
    private static final String WITHIN = "ST_DWithin(" + PICKUP + ", " + DROP + ", :radius)";
    private final JdbcClient jdbc;

    public DeliveryArea(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<AccountRepository.Restaurant> nearby(UUID customer, double lat, double lng) {
        return jdbc.sql("""
                SELECT a.id, c.display_name FROM actors a JOIN account_credentials c ON c.actor_id = a.id
                WHERE a.role = 'RESTAURANT' AND a.realm = (SELECT realm FROM actors WHERE id = :customer)
                  AND EXISTS (SELECT 1 FROM menu_items m WHERE m.restaurant_id = a.id AND m.available)
                  AND %s ORDER BY ST_Distance(%s, %s), a.id LIMIT 100
                """.formatted(WITHIN, PICKUP, DROP))
                .param("customer", customer).param("lat", lat).param("lng", lng).param("radius", RADIUS_METRES)
                .query((row, n) -> new AccountRepository.Restaurant(row.getObject("id", UUID.class),
                        row.getString("display_name"))).list();
    }

    public void requireDelivery(UUID restaurant, double lat, double lng) {
        boolean serves = jdbc.sql("SELECT EXISTS (SELECT 1 FROM actors a WHERE a.id = :id AND " + WITHIN + ")")
                .param("id", restaurant).param("lat", lat).param("lng", lng).param("radius", RADIUS_METRES)
                .query(Boolean.class).single();
        if (!serves) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OUTSIDE_DELIVERY_AREA",
                    "This restaurant does not deliver to that pin. Choose a closer restaurant.");
        }
    }
}
