package com.techdesk.ticket.ai.service;

import com.techdesk.ticket.ai.client.GroqLlamaClient;
import com.techdesk.ticket.ai.exception.GroqLlamaException;
import com.techdesk.ticket.ai.util.LlamaJsonSanitizer.SuggestFixPayload;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AiTriageService — the orchestration layer between GroqLlamaClient (HTTP) and
 * the callers in ticket-service (PriorityEngine, TicketAiController). GroqLlamaClient is mocked
 * throughout; these tests only verify AiTriageService's own fallback and prompt-building logic.
 */
@ExtendWith(MockitoExtension.class)
class AiTriageServiceTest {

    @Mock GroqLlamaClient groqClient;

    private AiTriageService aiTriageService;

    private AiTriageService service() {
        return new AiTriageService(groqClient);
    }

    // --- triagePriority ---

    @Test
    @DisplayName("triagePriority — AI disabled returns null (caller falls back to rule engine)")
    void triagePriority_disabled_returnsNull() {
        when(groqClient.isEnabled()).thenReturn(false);
        aiTriageService = service();

        AiTriageService.TriageResult result =
                aiTriageService.triagePriority("VPN down", "Cannot connect", "Engineering");

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("triagePriority — successful Groq call returns parsed priority and reasoning")
    void triagePriority_success_returnsParsedResult() {
        when(groqClient.isEnabled()).thenReturn(true);
        when(groqClient.complete(anyString(), anyString()))
                .thenReturn("{\"priority\": \"high\", \"reasoning\": \"multiple users affected\"}");
        aiTriageService = service();

        AiTriageService.TriageResult result =
                aiTriageService.triagePriority("VPN down", "Cannot connect", "Engineering");

        assertThat(result).isNotNull();
        assertThat(result.priority()).isEqualTo("HIGH");
        assertThat(result.reasoning()).isEqualTo("multiple users affected");
    }

    @Test
    @DisplayName("triagePriority — Groq failure returns null (triggers rule-based fallback)")
    void triagePriority_groqThrows_returnsNull() {
        when(groqClient.isEnabled()).thenReturn(true);
        when(groqClient.complete(anyString(), anyString()))
                .thenThrow(new GroqLlamaException("HTTP 429"));
        aiTriageService = service();

        AiTriageService.TriageResult result =
                aiTriageService.triagePriority("VPN down", "Cannot connect", "Engineering");

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("triagePriority — malformed/invalid-enum Groq output returns null, not an exception")
    void triagePriority_invalidModelOutput_returnsNullNotThrows() {
        when(groqClient.isEnabled()).thenReturn(true);
        when(groqClient.complete(anyString(), anyString()))
                .thenReturn("{\"priority\": \"URGENT\"}"); // not a valid enum value
        aiTriageService = service();

        AiTriageService.TriageResult result =
                aiTriageService.triagePriority("Title", "Description", null);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("triagePriority — null department is tolerated (wildcard, not sent as a literal 'null')")
    void triagePriority_nullDepartment_doesNotThrow() {
        when(groqClient.isEnabled()).thenReturn(true);
        when(groqClient.complete(anyString(), anyString()))
                .thenReturn("{\"priority\": \"LOW\", \"reasoning\": \"minor\"}");
        aiTriageService = service();

        AiTriageService.TriageResult result = aiTriageService.triagePriority("Title", "Description", null);

        assertThat(result.priority()).isEqualTo("LOW");
    }

    // --- suggestFix ---

    @Test
    @DisplayName("suggestFix — AI disabled returns a safe error payload, not null")
    void suggestFix_disabled_returnsErrorPayload() {
        when(groqClient.isEnabled()).thenReturn(false);
        aiTriageService = service();

        SuggestFixPayload payload = aiTriageService.suggestFix("My printer won't turn on");

        assertThat(payload).isNotNull();
        assertThat(payload.steps()).isNotEmpty();
    }

    @Test
    @DisplayName("suggestFix — successful Groq call returns the parsed title and steps")
    void suggestFix_success_returnsParsedPayload() {
        when(groqClient.isEnabled()).thenReturn(true);
        when(groqClient.complete(anyString(), anyString()))
                .thenReturn("{\"title\": \"Fix printer\", \"steps\": [\"Check power\", \"Check cable\", \"Restart\"]}");
        aiTriageService = service();

        SuggestFixPayload payload = aiTriageService.suggestFix("My printer won't turn on");

        assertThat(payload.title()).isEqualTo("Fix printer");
        assertThat(payload.steps()).hasSize(3);
    }

    @Test
    @DisplayName("suggestFix — Groq failure returns a safe error payload, never throws to the caller")
    void suggestFix_groqThrows_returnsErrorPayloadNotException() {
        when(groqClient.isEnabled()).thenReturn(true);
        when(groqClient.complete(anyString(), anyString()))
                .thenThrow(new GroqLlamaException("timeout"));
        aiTriageService = service();

        SuggestFixPayload payload = aiTriageService.suggestFix("Something is broken");

        assertThat(payload).isNotNull();
        assertThat(payload.steps()).isNotEmpty();
    }

    @Test
    @DisplayName("suggestFix — malformed Groq JSON output returns a safe error payload")
    void suggestFix_malformedOutput_returnsErrorPayload() {
        when(groqClient.isEnabled()).thenReturn(true);
        when(groqClient.complete(anyString(), anyString())).thenReturn("not json");
        aiTriageService = service();

        SuggestFixPayload payload = aiTriageService.suggestFix("Something is broken");

        assertThat(payload).isNotNull();
        assertThat(payload.steps()).isNotEmpty();
    }
}
