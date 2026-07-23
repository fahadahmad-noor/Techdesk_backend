package com.techdesk.ticket.ai.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.ticket.ai.exception.GroqLlamaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

/**
 * Defensive parser for raw Llama 3.3 JSON output.
 *
 * <p>Even with Groq's native JSON mode and a strict system prompt, the model can
 * return syntactically valid JSON with semantically invalid values (e.g.,
 * {@code "priority": "URGENT"}).  This utility class handles that gap.
 *
 * <h2>Sanitization steps</h2>
 * <ol>
 *   <li>Strip Markdown fences ({@code ```json ... ```}) if present.</li>
 *   <li>Parse into a Jackson {@link JsonNode}.</li>
 *   <li>Extract the named field.</li>
 *   <li>Validate against the allowed enum set.</li>
 *   <li>Throw {@link GroqLlamaException} if any step fails — caller triggers fallback.</li>
 * </ol>
 */
public final class LlamaJsonSanitizer {

    private static final Logger log = LoggerFactory.getLogger(LlamaJsonSanitizer.class);

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Set<String> VALID_PRIORITIES = Set.of("CRITICAL", "HIGH", "MEDIUM", "LOW");

    // Utility class — no instances.
    private LlamaJsonSanitizer() {}

    /**
     * Extracts and validates the {@code "priority"} field from Llama output.
     *
     * @param rawOutput the raw string returned by {@code GroqLlamaClient.complete()}.
     * @return validated priority string ({@code CRITICAL|HIGH|MEDIUM|LOW}).
     * @throws GroqLlamaException when parsing fails or the enum value is unknown.
     */
    public static String extractPriority(String rawOutput) {
        String value = extractField(rawOutput, "priority");
        String upper = value.toUpperCase();
        if (!VALID_PRIORITIES.contains(upper)) {
            log.warn("LlamaJsonSanitizer: unknown priority enum '{}' — triggering fallback", value);
            throw new GroqLlamaException("Invalid priority enum from LLM: '" + value + "'");
        }
        return upper;
    }

    /**
     * Extracts the {@code "reasoning"} field (optional — returns empty string on failure).
     *
     * @param rawOutput the raw string returned by {@code GroqLlamaClient.complete()}.
     * @return reasoning text, or {@code ""} if the field is absent or parse fails.
     */
    public static String extractReasoning(String rawOutput) {
        try {
            return extractField(rawOutput, "reasoning");
        } catch (GroqLlamaException e) {
            log.debug("No reasoning field in LLM output — using empty string");
            return "";
        }
    }

    /**
     * Extracts a named string field from a Llama JSON output string.
     *
     * @param rawOutput raw LLM string (may contain Markdown fences).
     * @param fieldName the JSON key to extract.
     * @return the string value of the field.
     * @throws GroqLlamaException on parse failure or missing / null field.
     */
    public static String extractField(String rawOutput, String fieldName) {
        String cleaned = stripMarkdownFences(rawOutput);
        try {
            JsonNode root = MAPPER.readTree(cleaned);
            JsonNode node = root.path(fieldName);
            if (node.isMissingNode() || node.isNull()) {
                throw new GroqLlamaException("Missing field '" + fieldName + "' in LLM output: " + cleaned);
            }
            return node.asText();
        } catch (GroqLlamaException rethrow) {
            throw rethrow;
        } catch (Exception e) {
            throw new GroqLlamaException("Failed to parse LLM JSON for field '" + fieldName + "': " + e.getMessage(), e);
        }
    }

    /**
     * Parses the full {@code "suggest-fix"} JSON payload:
     * {@code {"title": "...", "steps": ["...", "...", "..."]}}.
     *
     * @param rawOutput raw LLM string.
     * @return a {@link SuggestFixPayload} record.
     * @throws GroqLlamaException on parse failure.
     */
    public static SuggestFixPayload extractSuggestFix(String rawOutput) {
        String cleaned = stripMarkdownFences(rawOutput);
        try {
            JsonNode root = MAPPER.readTree(cleaned);
            String title = root.path("title").asText("Troubleshooting Steps");
            JsonNode stepsNode = root.path("steps");
            if (!stepsNode.isArray() || stepsNode.isEmpty()) {
                throw new GroqLlamaException("'steps' field missing or empty in suggest-fix LLM output");
            }
            String[] steps = new String[stepsNode.size()];
            for (int i = 0; i < stepsNode.size(); i++) {
                steps[i] = stepsNode.get(i).asText();
            }
            return new SuggestFixPayload(title, steps);
        } catch (GroqLlamaException rethrow) {
            throw rethrow;
        } catch (Exception e) {
            throw new GroqLlamaException("Failed to parse suggest-fix LLM output: " + e.getMessage(), e);
        }
    }

    // Strips leading/trailing Markdown code fences like ```json ... ``` if present.
    private static String stripMarkdownFences(String raw) {
        if (raw == null) return "";
        String trimmed = raw.strip();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return trimmed.substring(firstNewline + 1, lastFence).strip();
            }
        }
        return trimmed;
    }

    /** Structured payload returned by the suggest-fix endpoint. */
    public record SuggestFixPayload(String title, String[] steps) {}
}
