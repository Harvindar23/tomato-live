package com.tomato.live;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"tomato.eval.enabled=true", "TOMATO_PAYMENT_WEBHOOK_SECRET=local-webhook-test-only"})
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class OrderTest {
    private final HttpClient http = HttpClient.newHttpClient();
    private final JdbcTemplate database;
    private final ObjectMapper json;
    private final String baseUrl;
    private JsonNode actors;

    OrderTest(JdbcTemplate database, ObjectMapper json, @LocalServerPort int port) {
        this.database = database;
        this.json = json;
        this.baseUrl = "http://127.0.0.1:" + port;
    }

    @BeforeEach
    void createActors() throws Exception {
        var response = http.send(request("/api/eval/actors", null).POST(HttpRequest.BodyPublishers.ofString("""
                {"riders":1,"restaurants":2,"customers":2,"near":{"lat":28.6,"lng":77.2},"rider_capacity":2}
                """)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        actors = json.readTree(response.body());
    }

    @Test
    void concurrentRetriesCreateOneOrderAndOneHistoryEntry() {
        String key = UUID.randomUUID().toString();
        List<CompletableFuture<HttpResponse<String>>> submissions = IntStream.range(0, 12)
                .mapToObj(index -> http.sendAsync(createRequest(key, "349.00", 0), HttpResponse.BodyHandlers.ofString()))
                .toList();
        var orderIds = new HashSet<UUID>();
        for (var submission : submissions) {
            var result = submission.join();
            assertThat(result.statusCode()).isEqualTo(201);
            orderIds.add(orderId(result));
        }
        assertThat(orderIds).hasSize(1);
        assertThat(database.queryForObject("SELECT count(*) FROM orders WHERE idempotency_key = ?", Integer.class, key))
                .isEqualTo(1);
        assertThat(database.queryForObject("SELECT count(*) FROM order_status_history WHERE order_id = ?",
                Integer.class, orderIds.iterator().next())).isEqualTo(1);
    }

    @Test
    void rejectsKeyReuseWithDifferentPayloadAndScopesKeysToCustomer() throws Exception {
        String key = UUID.randomUUID().toString();
        var first = send(createRequest(key, "349.00", 0));
        var same = send(createRequest(key, "349", 0));
        assertThat(orderId(same)).isEqualTo(orderId(first));
        var conflict = send(createRequest(key, "350.00", 0));
        assertThat(conflict.statusCode()).isEqualTo(409);
        assertThat(conflict.body()).contains("IDEMPOTENCY_CONFLICT");
        assertThat(orderId(send(createRequest(key, "349.00", 1)))).isNotEqualTo(orderId(first));
        assertThat(send(createRequest(" ", "349.00", 0)).statusCode()).isEqualTo(400);
        assertThat(send(createRequest(null, "349.00", 0)).statusCode()).isEqualTo(400);
    }

    @Test
    void enforcesOwnershipPaymentAndLegalTransitions() throws Exception {
        UUID id = orderId(send(createRequest(UUID.randomUUID().toString(), "349.00", 0)));
        var restaurant = token("restaurants", 0);
        var rider = token("riders", 0);
        assertThat(send(request("/api/orders/" + id, token("customers", 1)).GET().build()).statusCode()).isEqualTo(403);
        assertThat(transition(id, token("restaurants", 1), "ACCEPTED").statusCode()).isEqualTo(403);
        assertThat(transition(id, restaurant, "READY").body()).contains("INVALID_TRANSITION");
        assertThat(transition(id, restaurant, "ACCEPTED").body()).contains("PAYMENT_REQUIRED");
        String payment = paymentBody(UUID.randomUUID(), id, "349.00");
        assertThat(send(paymentRequest(payment, sign(payment, Instant.now()))).statusCode()).isEqualTo(200);
        assertThat(transition(id, restaurant, "ACCEPTED").statusCode()).isEqualTo(200);
        assertThat(transition(id, token("customers", 0), "CANCELLED").statusCode()).isEqualTo(409);
        assertThat(transition(id, restaurant, "READY").statusCode()).isEqualTo(200);
        assertThat(transition(id, rider, "PICKED_UP").statusCode()).isEqualTo(403);
        database.update("UPDATE orders SET rider_id = ? WHERE id = ?", actorId("riders", 0), id);
        assertThat(transition(id, rider, "DELIVERED").statusCode()).isEqualTo(409);
        assertThat(transition(id, rider, "PICKED_UP").statusCode()).isEqualTo(200);
        assertThat(transition(id, rider, "DELIVERED").body()).contains("DELIVERED");
        assertThat(transition(id, restaurant, "CANCELLED").statusCode()).isEqualTo(409);
    }

    @Test
    void rejectsTamperedStaleAndReplayedPayments() throws Exception {
        UUID order = orderId(send(createRequest(UUID.randomUUID().toString(), "349.00", 0)));
        UUID event = UUID.randomUUID();
        String valid = paymentBody(event, order, "349");
        String wrongAmount = paymentBody(event, order, "350");
        String signature = sign(valid, Instant.now());
        assertThat(send(paymentRequest(wrongAmount, signature)).statusCode()).isEqualTo(401);
        assertThat(send(paymentRequest(valid, sign(valid, Instant.now().minusSeconds(301)))).statusCode()).isEqualTo(401);
        assertThat(send(paymentRequest(wrongAmount, sign(wrongAmount, Instant.now()))).body())
                .contains("PAYMENT_AMOUNT_MISMATCH");
        assertThat(transition(order, token("restaurants", 0), "ACCEPTED").body()).contains("PAYMENT_REQUIRED");
        assertThat(send(paymentRequest(valid, signature)).statusCode()).isEqualTo(200);
        assertThat(send(paymentRequest(valid, signature)).body()).contains("DUPLICATE_PAYMENT_EVENT");
        assertThat(database.queryForObject("SELECT count(*) FROM payment_events WHERE order_id = ?", Integer.class, order))
                .isEqualTo(1);
    }

    private String paymentBody(UUID event, UUID order, String amount) {
        return """
                {"id":"%s","type":"payment.succeeded","data":{"order_id":"%s","amount":%s}}
                """.formatted(event, order, amount);
    }

    private String sign(String body, Instant timestamp) throws Exception {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("local-webhook-test-only".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        long seconds = timestamp.getEpochSecond();
        byte[] digest = mac.doFinal((seconds + "." + body).getBytes(StandardCharsets.UTF_8));
        return "t=" + seconds + ",v1=" + HexFormat.of().formatHex(digest);
    }

    private HttpRequest paymentRequest(String body, String signature) {
        return request("/api/payments/webhook", null).header("X-Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private HttpRequest createRequest(String key, String total, int customerIndex) {
        String body = """
                {"restaurant_id":"%s","total":%s,"delivery_lat":28.61,"delivery_lng":77.21}
                """.formatted(actorId("restaurants", 0), total);
        var request = request("/api/orders", token("customers", customerIndex));
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        return request.POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private HttpResponse<String> transition(UUID id, String token, String status) throws Exception {
        var body = HttpRequest.BodyPublishers.ofString("{\"status\":\"" + status + "\"}");
        return send(request("/api/orders/" + id + "/status", token).POST(body).build());
    }

    private UUID orderId(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(201);
        return UUID.fromString(json.readTree(response.body()).get("id").asString());
    }

    private UUID actorId(String role, int index) {
        return UUID.fromString(actors.get(role).get(index).get("id").asString());
    }

    private String token(String role, int index) {
        return actors.get(role).get(index).get("token").asString();
    }

    private HttpRequest.Builder request(String path, String token) {
        var builder = HttpRequest.newBuilder(URI.create(baseUrl + path)).header("Content-Type", "application/json");
        return token == null ? builder : builder.header("Authorization", "Bearer " + token);
    }

    private HttpResponse<String> send(HttpRequest request) throws Exception {
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
