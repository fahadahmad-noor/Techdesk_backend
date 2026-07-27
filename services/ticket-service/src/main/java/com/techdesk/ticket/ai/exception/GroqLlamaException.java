package com.techdesk.ticket.ai.exception;

/**
 * Unified runtime exception for all Groq API failures.
 *
 * <p>Thrown by {@code GroqLlamaClient} on:
 * <ul>
 *   <li>Connection timeout (> 1 s)</li>
 *   <li>Request timeout (> 5 s)</li>
 *   <li>HTTP 429 Rate Limit</li>
 *   <li>HTTP 4xx / 5xx errors</li>
 *   <li>Network I/O failure</li>
 *   <li>Malformed / empty response body</li>
 * </ul>
 *
 * <p>Callers (e.g. {@code AiTriageService}) catch this single type to trigger
 * graceful fallback to the keyword-based {@code PriorityEngine} without leaking
 * implementation details to upper layers.
 */
public class GroqLlamaException extends RuntimeException {

    public GroqLlamaException(String message) {
        super(message);
    }

    public GroqLlamaException(String message, Throwable cause) {
        super(message, cause);
    }
}
