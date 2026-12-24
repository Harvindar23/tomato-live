package com.tomato.live.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
class GeminiToolRouter {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ObjectMapper json;
    private final String apiKey;
    private final URI endpoint;

    GeminiToolRouter(ObjectMapper json, @Value("${TOMATO_GEMINI_API_KEY:}") String apiKey,
                     @Value("${TOMATO_GEMINI_MODEL:gemini-2.5-flash-lite}") String model) {
        if (!model.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("Invalid Gemini model name.");
        }
        this.json = json;
        this.apiKey = apiKey;
        this.endpoint = URI.create("https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent");
    }

    Optional<SupportTool> choose(String question) {
        if (apiKey.isBlank()) {
            return Optional.empty();
        }

        var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(4))
                .header("x-goog-api-key", apiKey).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload(question)))).build();
        try {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return Optional.empty();
            }
            return readTool(response.body());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (IOException | tools.jackson.core.JacksonException error) {
            return Optional.empty();
        }
    }

    private Map<String, Object> payload(String question) {
        var declarations = List.of(
                Map.of("name", SupportTool.ORDER_STATUS.functionName(), "description", "Get current order status and ETA"),
                Map.of("name", SupportTool.DELAY_REASON.functionName(), "description", "Get verified reasons for a delay"));
        return Map.of("contents", List.of(Map.of("parts", List.of(Map.of("text", question)))),
                "tools", List.of(Map.of("functionDeclarations", declarations)),
                "toolConfig", Map.of("functionCallingConfig", Map.of("mode", "ANY")));
    }

    private Optional<SupportTool> readTool(String body) {
        var parts = json.readTree(body).path("candidates").path(0).path("content").path("parts");
        for (var part : parts) {
            String name = part.path("functionCall").path("name").asString();
            for (var tool : SupportTool.values()) {
                if (tool.functionName().equals(name)) {
                    return Optional.of(tool);
                }
            }
        }
        return Optional.empty();
    }
}
