package com.techdesk.ticket.ai.controller;

import com.techdesk.ticket.ai.service.AiTriageService;
import com.techdesk.ticket.ai.util.LlamaJsonSanitizer.SuggestFixPayload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * JWT-protected AI endpoints exposed under {@code /api/tickets/ai/**}.
 *
 * <p>All endpoints require a valid JWT (enforced by Spring Security filter chain).
 * Only authenticated employees, IT staff, and managers may call these endpoints.
 * No new gateway routing rules are required — the API Gateway already forwards
 * all {@code /api/tickets/**} traffic to this service.
 */
@RestController
@RequestMapping("/api/tickets/ai")
@Validated
public class TicketAiController {

    private final AiTriageService aiTriageService;

    public TicketAiController(AiTriageService aiTriageService) {
        this.aiTriageService = aiTriageService;
    }

    /**
     * Generates a 3-step self-service troubleshooting guide for the described issue.
     *
     * <p>The frontend calls this endpoint with an 800ms debounce guard after the
     * description exceeds 30 characters.  A safe fallback payload is always returned
     * even if the AI call fails — this endpoint never returns 5xx.
     *
     * @param req the suggest-fix request containing the issue description.
     * @return a JSON payload with a {@code title} and {@code steps} array.
     */
    @PostMapping("/suggest-fix")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SuggestFixResponse> suggestFix(@RequestBody @Validated SuggestFixRequest req) {
        SuggestFixPayload payload = aiTriageService.suggestFix(req.description());
        return ResponseEntity.ok(new SuggestFixResponse(payload.title(), payload.steps()));
    }

    /** Request body for the suggest-fix endpoint. */
    public record SuggestFixRequest(
            @NotBlank(message = "description must not be blank")
            @Size(min = 10, max = 2000, message = "description must be between 10 and 2000 characters")
            String description
    ) {}

    /** Response body for the suggest-fix endpoint. */
    public record SuggestFixResponse(String title, String[] steps) {}
}
