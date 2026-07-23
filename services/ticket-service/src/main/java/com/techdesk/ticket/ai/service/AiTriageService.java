package com.techdesk.ticket.ai.service;

import com.techdesk.ticket.ai.client.GroqLlamaClient;
import com.techdesk.ticket.ai.exception.GroqLlamaException;
import com.techdesk.ticket.ai.util.LlamaJsonSanitizer;
import com.techdesk.ticket.ai.util.LlamaJsonSanitizer.SuggestFixPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Application-layer orchestrator for all AI triage and fix-suggestion logic.
 *
 * <p><strong>Separation of concerns</strong>:
 * <ul>
 *   <li>{@code GroqLlamaClient} — pure infrastructure (HTTP, auth, timeouts).</li>
 *   <li>{@code LlamaJsonSanitizer} — defensive parsing and enum validation.</li>
 *   <li><strong>This class</strong> — prompt templates and business logic.</li>
 * </ul>
 *
 * <h2>Triage System Prompt Contract</h2>
 * <p>The system prompt explicitly instructs Llama 3.3 to respond ONLY with a
 * JSON object.  Combined with Groq's native {@code response_format: json_object},
 * this eliminates free-text preambles like "Great question! ...".
 *
 * <h2>Fallback</h2>
 * <p>Both public methods are designed to never throw to callers:
 * {@link #triagePriority} returns {@code null} on failure (caller uses rule-based
 * fallback), and {@link #suggestFix} returns an error-payload on failure.
 */
@Service
public class AiTriageService {

    private static final Logger log = LoggerFactory.getLogger(AiTriageService.class);

    // ── Triage system prompt ─────────────────────────────────────────────────
    // Strict JSON-only contract.  No prose allowed.
    private static final String TRIAGE_SYSTEM_PROMPT = """
            You are an IT Service Desk Triage AI. Analyze the ticket and return ONLY a valid JSON object.
            Do NOT include any explanation, preamble, or markdown.
            Your response MUST be exactly:
            {"priority": "<value>", "reasoning": "<one sentence>"}
            Where "priority" is exactly one of: CRITICAL, HIGH, MEDIUM, LOW
            - CRITICAL: total outage affecting many users or business-critical data at risk
            - HIGH: significant degradation affecting multiple users or important business function
            - MEDIUM: partial issue affecting one or a few users, workaround available
            - LOW: minor inconvenience, cosmetic issue, or general question
            """;

    // ── Suggest-fix system prompt ────────────────────────────────────────────
    private static final String SUGGEST_FIX_SYSTEM_PROMPT = """
            You are an IT Support Specialist. Return ONLY a valid JSON object with exactly 3 troubleshooting steps.
            Do NOT include any explanation, preamble, or markdown.
            Your response MUST be exactly:
            {"title": "<short clear title>", "steps": ["<step 1>", "<step 2>", "<step 3>"]}
            Keep each step concise and actionable (one sentence).
            """;

    private final GroqLlamaClient groqClient;

    public AiTriageService(GroqLlamaClient groqClient) {
        this.groqClient = groqClient;
    }

    /**
     * Calls Llama 3.3 to classify ticket priority.
     *
     * @param title       ticket title.
     * @param description ticket description.
     * @param department  reporter's department (may be null/blank).
     * @return {@link TriageResult} with priority and reasoning,
     *         or {@code null} if AI is disabled/unavailable (triggers rule-based fallback).
     */
    public TriageResult triagePriority(String title, String description, String department) {
        if (!groqClient.isEnabled()) {
            log.debug("Groq AI disabled — using rule-based fallback");
            return null;
        }

        String userMessage = buildTriageUserMessage(title, description, department);

        try {
            String rawOutput = groqClient.complete(TRIAGE_SYSTEM_PROMPT, userMessage);
            String priority  = LlamaJsonSanitizer.extractPriority(rawOutput);
            String reasoning = LlamaJsonSanitizer.extractReasoning(rawOutput);
            log.info("AI triage result: priority={} reasoning=\"{}\"", priority, reasoning);
            return new TriageResult(priority, reasoning);

        } catch (GroqLlamaException e) {
            log.warn("AI triage failed — falling back to rule engine: {}", e.getMessage());
            return null; // null → caller uses keyword rules
        }
    }

    /**
     * Calls Llama 3.3 to generate a 3-step self-service fix for the described issue.
     *
     * @param description employee-supplied ticket description (min 30 chars expected by caller).
     * @return {@link SuggestFixPayload} with title + steps, or a safe error payload on failure.
     */
    public SuggestFixPayload suggestFix(String description) {
        if (!groqClient.isEnabled()) {
            return errorPayload("AI suggestions are not available at this time.");
        }

        try {
            String rawOutput = groqClient.complete(SUGGEST_FIX_SYSTEM_PROMPT, description);
            return LlamaJsonSanitizer.extractSuggestFix(rawOutput);

        } catch (GroqLlamaException e) {
            log.warn("AI suggest-fix failed: {}", e.getMessage());
            return errorPayload("Could not generate suggestions. Please describe your issue and submit the ticket.");
        }
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private String buildTriageUserMessage(String title, String description, String department) {
        StringBuilder sb = new StringBuilder();
        sb.append("Ticket Title: ").append(title).append("\n");
        sb.append("Description: ").append(description).append("\n");
        if (department != null && !department.isBlank()) {
            sb.append("Reporter Department: ").append(department).append("\n");
        }
        return sb.toString();
    }

    private SuggestFixPayload errorPayload(String message) {
        return new SuggestFixPayload(message, new String[]{"Please submit the ticket and an IT agent will assist you."});
    }

    /** Result record returned by {@link #triagePriority}. */
    public record TriageResult(String priority, String reasoning) {}
}
