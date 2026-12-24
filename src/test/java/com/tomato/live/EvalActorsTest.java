package com.tomato.live;

import com.tomato.live.auth.JwtTokens;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestConstructor;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "tomato.eval.enabled=true")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class EvalActorsTest {
    private static final String REQUEST = """
            {"riders":1,"restaurants":1,"customers":1,"near":{"lat":28.6,"lng":77.2},"rider_capacity":2}
            """;
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper json;
    private final JdbcTemplate database;
    private final JwtEncoder encoder;
    private final String baseUrl;

    EvalActorsTest(ObjectMapper json, JdbcTemplate database, JwtEncoder encoder, @LocalServerPort int port) {
        this.json = json;
        this.database = database;
        this.encoder = encoder;
        this.baseUrl = "http://127.0.0.1:" + port;
    }

    @Test
    void createsActorsWithExpectedShapeAndEnforcesRiderOwnership() throws Exception {
        var response = create(REQUEST);
        assertThat(response.statusCode()).isEqualTo(200);
        var body = json.readTree(response.body());
        var rider = body.get("riders").get(0);
        var restaurant = body.get("restaurants").get(0);
        var customer = body.get("customers").get(0);
        assertThat(rider.get("capacity").asInt()).isEqualTo(2);
        assertThat(restaurant.has("capacity")).isFalse();
        assertThat(customer.has("capacity")).isFalse();
        String riderId = rider.get("id").asString();
        assertThat(database.queryForObject("SELECT capacity FROM actors WHERE id = ?::uuid", Integer.class, riderId))
                .isEqualTo(2);
        String riderToken = rider.get("token").asString();
        String path = "/api/riders/" + riderId + "/offers";
        assertThat(status(path, riderToken)).isEqualTo(404);
        assertThat(status("/api/riders/" + customer.get("id").asString() + "/offers", riderToken)).isEqualTo(403);
        assertThat(status(path, customer.get("token").asString())).isEqualTo(403);
        assertThat(status(path, restaurant.get("token").asString())).isEqualTo(403);
    }

    @Test
    void rejectsInvalidCoordinatesAndCapacity() throws Exception {
        assertThat(create(REQUEST.replace("28.6", "91")).statusCode()).isEqualTo(400);
        assertThat(create(REQUEST.replace("capacity\":2", "capacity\":0")).body()).contains("VALIDATION_FAILED");
    }

    @Test
    void rejectsInvalidAndExpiredTokens() throws Exception {
        assertThat(status("/api/orders", "invalid-token")).isEqualTo(401);
        assertThat(status("/api/orders", signedToken("CUSTOMER", Instant.now().minusSeconds(120)))).isEqualTo(401);
    }

    @Test
    void restrictsAdminRoutesToAdminTokens() throws Exception {
        Instant expiry = Instant.now().plusSeconds(120);
        assertThat(status("/api/admin/test", signedToken("CUSTOMER", expiry))).isEqualTo(403);
        assertThat(status("/api/admin/test", signedToken("ADMIN", expiry))).isEqualTo(404);
    }

    private String signedToken(String role, Instant expiresAt) {
        var claims = JwtClaimsSet.builder().issuer(JwtTokens.ISSUER).subject("test-actor")
                .issuedAt(expiresAt.minusSeconds(300)).expiresAt(expiresAt).claim("roles", List.of(role)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private HttpResponse<String> create(String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/eval/actors"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private int status(String path, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(baseUrl + path)).header("Authorization", "Bearer " + token)
                .GET().build();
        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
