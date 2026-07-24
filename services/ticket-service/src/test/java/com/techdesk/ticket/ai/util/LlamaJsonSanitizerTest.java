package com.techdesk.ticket.ai.util;

import com.techdesk.ticket.ai.exception.GroqLlamaException;
import com.techdesk.ticket.ai.util.LlamaJsonSanitizer.SuggestFixPayload;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for LlamaJsonSanitizer — the defensive parser standing between raw (possibly
 * malformed or semantically-invalid) LLM output and the rest of the AI triage pipeline.
 */
class LlamaJsonSanitizerTest {

    // --- extractPriority ---

    @Test
    @DisplayName("extractPriority — valid enum value is uppercased and returned")
    void extractPriority_valid_returnsUppercased() {
        String raw = "{\"priority\": \"high\", \"reasoning\": \"multiple users affected\"}";
        assertThat(LlamaJsonSanitizer.extractPriority(raw)).isEqualTo("HIGH");
    }

    @Test
    @DisplayName("extractPriority — unknown enum value throws (triggers fallback)")
    void extractPriority_unknownEnum_throws() {
        String raw = "{\"priority\": \"URGENT\", \"reasoning\": \"n/a\"}";
        assertThatThrownBy(() -> LlamaJsonSanitizer.extractPriority(raw))
                .isInstanceOf(GroqLlamaException.class)
                .hasMessageContaining("URGENT");
    }

    @Test
    @DisplayName("extractPriority — strips markdown code fences before parsing")
    void extractPriority_markdownFenced_stillParses() {
        String raw = "```json\n{\"priority\": \"critical\", \"reasoning\": \"outage\"}\n```";
        assertThat(LlamaJsonSanitizer.extractPriority(raw)).isEqualTo("CRITICAL");
    }

    @Test
    @DisplayName("extractPriority — malformed JSON throws")
    void extractPriority_malformedJson_throws() {
        assertThatThrownBy(() -> LlamaJsonSanitizer.extractPriority("not json at all"))
                .isInstanceOf(GroqLlamaException.class);
    }

    // --- extractReasoning ---

    @Test
    @DisplayName("extractReasoning — present field is returned as-is")
    void extractReasoning_present_returnsText() {
        String raw = "{\"priority\": \"LOW\", \"reasoning\": \"cosmetic issue\"}";
        assertThat(LlamaJsonSanitizer.extractReasoning(raw)).isEqualTo("cosmetic issue");
    }

    @Test
    @DisplayName("extractReasoning — missing field returns empty string, never throws")
    void extractReasoning_missing_returnsEmptyString() {
        String raw = "{\"priority\": \"LOW\"}";
        assertThat(LlamaJsonSanitizer.extractReasoning(raw)).isEmpty();
    }

    // --- extractSuggestFix ---

    @Test
    @DisplayName("extractSuggestFix — well-formed payload parses title and all steps")
    void extractSuggestFix_valid_parsesTitleAndSteps() {
        String raw = "{\"title\": \"Fix VPN\", \"steps\": [\"Restart client\", \"Check credentials\", \"Reconnect\"]}";
        SuggestFixPayload payload = LlamaJsonSanitizer.extractSuggestFix(raw);

        assertThat(payload.title()).isEqualTo("Fix VPN");
        assertThat(payload.steps()).containsExactly("Restart client", "Check credentials", "Reconnect");
    }

    @Test
    @DisplayName("extractSuggestFix — missing title falls back to a default title")
    void extractSuggestFix_missingTitle_usesDefault() {
        String raw = "{\"steps\": [\"Step one\"]}";
        SuggestFixPayload payload = LlamaJsonSanitizer.extractSuggestFix(raw);

        assertThat(payload.title()).isEqualTo("Troubleshooting Steps");
    }

    @Test
    @DisplayName("extractSuggestFix — empty steps array throws (triggers fallback)")
    void extractSuggestFix_emptySteps_throws() {
        String raw = "{\"title\": \"Fix it\", \"steps\": []}";
        assertThatThrownBy(() -> LlamaJsonSanitizer.extractSuggestFix(raw))
                .isInstanceOf(GroqLlamaException.class);
    }

    @Test
    @DisplayName("extractSuggestFix — missing steps field throws")
    void extractSuggestFix_missingSteps_throws() {
        String raw = "{\"title\": \"Fix it\"}";
        assertThatThrownBy(() -> LlamaJsonSanitizer.extractSuggestFix(raw))
                .isInstanceOf(GroqLlamaException.class);
    }

    @Test
    @DisplayName("extractSuggestFix — strips markdown fences before parsing")
    void extractSuggestFix_markdownFenced_stillParses() {
        String raw = "```json\n{\"title\": \"Fix\", \"steps\": [\"a\", \"b\", \"c\"]}\n```";
        SuggestFixPayload payload = LlamaJsonSanitizer.extractSuggestFix(raw);

        assertThat(payload.steps()).hasSize(3);
    }
}
