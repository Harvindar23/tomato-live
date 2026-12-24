package com.tomato.live;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestConstructor;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"tomato.eval.enabled=false", "tomato.dispatch.enabled=false"})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class FoundationTest {
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final JdbcTemplate database;
    private final String baseUrl;

    FoundationTest(JdbcTemplate database, @LocalServerPort int port) {
        this.database = database;
        this.baseUrl = "http://127.0.0.1:" + port;
    }

    @Test
    void migratesAndChecksPostgis() {
        assertThat(database.queryForObject("SELECT success FROM flyway_schema_history WHERE version = '1'",
                Boolean.class)).isTrue();
        assertThat(database.queryForObject(
                "SELECT ST_DWithin('POINT(77 28)'::geography, 'POINT(77.001 28)'::geography, 150)",
                Boolean.class)).isTrue();
    }

    @Test
    void servesHealthAndApiDocumentation() throws Exception {
        assertThat(get("/actuator/health").body()).contains("\"status\":\"UP\"");
        assertThat(get("/docs").body()).contains("Swagger UI");
        assertThat(get("/v3/api-docs").body()).contains("\"openapi\"", "\"paths\"", "bearerAuth",
                "Idempotency-Key", "X-Signature", "/api/orders/{id}/track");
        assertThat(get("/").body()).contains("/docs");
    }

    @Test
    void deniesUnauthenticatedRequestsWithoutStartingASession() throws Exception {
        var response = get("/api/orders");
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("\"code\":\"UNAUTHORIZED\"");
        assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
    }

    private HttpResponse<String> get(String path) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void doesNotExposeEvaluationActorsByDefault() throws Exception {
        var request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/eval/actors"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        assertThat(client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(404);
    }
}
