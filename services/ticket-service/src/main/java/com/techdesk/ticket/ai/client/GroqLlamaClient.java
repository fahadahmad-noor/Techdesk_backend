package com.techdesk.ticket.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.techdesk.ticket.ai.exception.GroqLlamaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Pure infrastructure client for the Groq Chat Completions API.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Build and sign the HTTP request (Bearer token, JSON body).</li>
 *   <li>Enforce timeouts: 1 s connect, 5 s total (this call is synchronous in the
 *       ticket-creation request path, so the budget is kept tight).</li>
 *   <li>Force Groq's native JSON mode via {@code response_format: {type: json_object}}.</li>
 *   <li>Translate every failure (timeout, 429, 4xx/5xx, malformed body) into a
 *       {@link GroqLlamaException} so callers have a single catch point.</li>
 * </ul>
 *
 * <p>This class is intentionally stateless and contains zero prompt logic.
 * All prompt templates live in {@code AiTriageService}.
 */
@Component
public class GroqLlamaClient {

    private static final Logger log = LoggerFactory.getLogger(GroqLlamaClient.class);

    private static final String GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions";

    @Value("${groq.api-key:}")
    private String apiKey;

    @Value("${groq.model:llama-3.3-70b-versatile}")
    private String model;

    @Value("${groq.max-tokens:256}")
    private int maxTokens;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // Single shared HttpClient. This call sits synchronously in the ticket-creation request
    // path (see PriorityEngine.evaluate), so the timeout budget directly caps how long a slow
    // or rate-limited Groq response can stall every ticket creation before falling back to the
    // rule engine — kept tight (1s connect / 3s total) rather than the original 3s/10s.
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient httpClient;

    // Spring uses this — real HttpClient with the tight timeout budget above.
    public GroqLlamaClient() {
        this(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    }

    // Package-private — lets tests inject a mocked HttpClient instead of hitting the network.
    GroqLlamaClient(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    /**
     * Returns {@code true} when a Groq API key is configured, {@code false} when
     * the feature is intentionally disabled (no key in environment).
     */
    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Sends a chat completion request to Groq.
     *
     * @param systemPrompt the system prompt that enforces JSON-only output.
     * @param userMessage  the user content (ticket description, title, etc.).
     * @return raw JSON string from the model's first choice content.
     * @throws GroqLlamaException on any failure (timeout / rate-limit / error response / bad body).
     */
    public String complete(String systemPrompt, String userMessage) {
        if (!isEnabled()) {
            throw new GroqLlamaException("Groq API key is not configured — AI triage disabled");
        }

        String requestBody = buildRequestBody(systemPrompt, userMessage);
        log.debug("Groq request model={} maxTokens={}", model, maxTokens);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(GROQ_CHAT_URL))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .timeout(REQUEST_TIMEOUT)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new GroqLlamaException("Network error calling Groq API: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new GroqLlamaException("Groq API call interrupted", e);
        }

        int statusCode = response.statusCode();
        if (statusCode == 429) {
            log.warn("Groq rate limit hit (HTTP 429) — triggering fallback");
            throw new GroqLlamaException("Groq API rate limit exceeded (HTTP 429)");
        }
        if (statusCode < 200 || statusCode >= 300) {
            log.warn("Groq API returned HTTP {} — triggering fallback. Body: {}", statusCode,
                    response.body().substring(0, Math.min(200, response.body().length())));
            throw new GroqLlamaException("Groq API returned HTTP " + statusCode);
        }

        return extractContent(response.body());
    }

    // Builds the Groq chat completion request body with JSON mode enabled.
    private String buildRequestBody(String systemPrompt, String userMessage) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", maxTokens);

        // Force structured JSON output — Groq native JSON mode
        ObjectNode responseFormat = objectMapper.createObjectNode();
        responseFormat.put("type", "json_object");
        body.set("response_format", responseFormat);

        ArrayNode messages = objectMapper.createArrayNode();

        ObjectNode system = objectMapper.createObjectNode();
        system.put("role", "system");
        system.put("content", systemPrompt);
        messages.add(system);

        ObjectNode user = objectMapper.createObjectNode();
        user.put("role", "user");
        user.put("content", userMessage);
        messages.add(user);

        body.set("messages", messages);

        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            throw new GroqLlamaException("Failed to serialize Groq request body", e);
        }
    }

    // Extracts the model's reply content from the Groq response envelope.
    private String extractContent(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new GroqLlamaException("Groq response has no choices: " + responseBody.substring(0, Math.min(200, responseBody.length())));
            }
            String content = choices.get(0).path("message").path("content").asText(null);
            if (content == null || content.isBlank()) {
                throw new GroqLlamaException("Groq response content is empty");
            }
            log.debug("Groq raw content: {}", content);
            return content;
        } catch (GroqLlamaException rethrow) {
            throw rethrow;
        } catch (Exception e) {
            throw new GroqLlamaException("Failed to parse Groq response envelope: " + e.getMessage(), e);
        }
    }
}
