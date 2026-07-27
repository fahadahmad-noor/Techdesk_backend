package com.techdesk.ticket.category.service;

import com.techdesk.ticket.ai.service.AiTriageService;
import com.techdesk.ticket.category.dto.response.PriorityPreviewResponse;
import com.techdesk.ticket.category.entity.PriorityRule;
import com.techdesk.ticket.category.repository.PriorityRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Core priority scoring engine.
 *
 * <h2>Algorithm</h2>
 * <ol>
 * <li>Fetch all active rules for the given category.</li>
 * <li>For each rule evaluate a <em>compound match</em>:
 * keyword match (OR across list) AND department match.</li>
 * <li>Each matching rule contributes its {@code weight} to its
 * {@code resultPriority} bucket (weighted-sum, not first-match).</li>
 * <li>The bucket with the highest accumulated weight wins.</li>
 * <li>Tie-break: CRITICAL &gt; HIGH &gt; MEDIUM &gt; LOW — safer to
 * over-escalate.</li>
 * <li>If top-2 buckets differ by ≤ {@code conflictThreshold}, a
 * {@link PriorityConflictEvent} is published for audit logging.</li>
 * <li>No rules or no matches → default MEDIUM.</li>
 * </ol>
 */
@Service
@Transactional(readOnly = true)
public class PriorityEngine {

    private static final Logger log = LoggerFactory.getLogger(PriorityEngine.class);

    /** Severity order for tie-breaking: higher index = higher severity. */
    private static final List<String> SEVERITY_ORDER = List.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final PriorityRuleRepository ruleRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AiTriageService aiTriageService;

    /**
     * Maximum score difference between top-2 buckets that triggers a conflict
     * alert.
     */
    @Value("${priority.conflict-threshold:1}")
    private int conflictThreshold;

    public PriorityEngine(PriorityRuleRepository ruleRepository,
            ApplicationEventPublisher eventPublisher,
            AiTriageService aiTriageService) {
        this.ruleRepository = ruleRepository;
        this.eventPublisher = eventPublisher;
        this.aiTriageService = aiTriageService;
    }

    // Evaluates priority for a ticket without persisting anything and returns a full scoring breakdown.
    // Strategy: try AI triage first; on null (AI disabled/unavailable) fall back to keyword rules.
    public PriorityPreviewResponse evaluate(UUID categoryId,
                                            String description,
                                            String reporterDept) {
        return evaluate(categoryId, null, description, reporterDept);
    }

    // Overload that also accepts a ticket title for richer AI triage context.
    public PriorityPreviewResponse evaluate(UUID categoryId,
                                            String title,
                                            String description,
                                            String reporterDept) {

        // ── Step 1: attempt AI triage ──────────────────────────────────────
        AiTriageService.TriageResult aiResult = aiTriageService.triagePriority(
                title != null ? title : "", description, reporterDept);

        if (aiResult != null) {
            log.info("AI triage succeeded: priority={} for category={}", aiResult.priority(), categoryId);
            Map<String, Integer> emptyBuckets = new LinkedHashMap<>();
            emptyBuckets.put("CRITICAL", 0);
            emptyBuckets.put("HIGH",     0);
            emptyBuckets.put("MEDIUM",   0);
            emptyBuckets.put("LOW",      0);
            // Stamp the AI-chosen bucket with a nominal score of 100 for transparency.
            emptyBuckets.put(aiResult.priority(), 100);
            return new PriorityPreviewResponse(
                    aiResult.priority(), emptyBuckets, false, List.of(),
                    "AI triage: " + aiResult.reasoning());
        }

        // ── Step 2: AI unavailable — fall back to keyword rules ────────────
        log.info("AI triage unavailable — using keyword rule engine for category={}", categoryId);

        List<PriorityRule> rules = ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId);

        if (rules.isEmpty()) {
            log.debug("No active rules for categoryId={}", categoryId);
            return defaultResponse("No priority rules are configured for this category");
        }

        Map<String, Integer> buckets = new LinkedHashMap<>();
        buckets.put("CRITICAL", 0);
        buckets.put("HIGH",     0);
        buckets.put("MEDIUM",   0);
        buckets.put("LOW",      0);

        List<UUID> matchedRuleIds = new ArrayList<>();

        for (PriorityRule rule : rules) {
            if (ruleMatches(rule, description, reporterDept)) {
                buckets.merge(rule.getResultPriority(), rule.getWeight(), Integer::sum);
                matchedRuleIds.add(rule.getId());
            }
        }

        boolean anyMatch = buckets.values().stream().anyMatch(v -> v > 0);
        if (!anyMatch) {
            log.debug("Rules present but none matched for categoryId={}", categoryId);
            return defaultResponse("No rules matched the provided description and department");
        }

        String winner = determineWinner(buckets);

        boolean conflictDetected = checkConflict(buckets, winner, categoryId,
                description, matchedRuleIds);

        log.info("Priority engine result: category={} priority={} conflict={} matchedRules={}",
                categoryId, winner, conflictDetected, matchedRuleIds.size());

        return new PriorityPreviewResponse(winner, buckets, conflictDetected, matchedRuleIds, null);
    }

    // Evaluates the compound gate for keyword and department matching.
    private boolean ruleMatches(PriorityRule rule, String description, String reporterDept) {
        return keywordMatches(rule.getKeywords(), description)
                && departmentMatches(rule.getReporterDept(), reporterDept);
    }

    private boolean keywordMatches(String keywordsRaw, String description) {
        if (keywordsRaw == null || keywordsRaw.isBlank()) {
            return true; // wildcard — matches any description
        }
        String lowerDesc = description.toLowerCase(Locale.ROOT);
        return Arrays.stream(keywordsRaw.split(","))
                .map(String::trim)
                .filter(kw -> !kw.isEmpty())
                .anyMatch(kw -> lowerDesc.contains(kw.toLowerCase(Locale.ROOT)));
    }

    private boolean departmentMatches(String ruleDept, String requestDept) {
        if (ruleDept == null || ruleDept.isBlank()) {
            return true; // wildcard — matches any department
        }
        return ruleDept.equalsIgnoreCase(requestDept);
    }

    /**
     * Picks the priority bucket with the highest score.
     * Tie-break: higher severity wins (CRITICAL &gt; HIGH &gt; MEDIUM &gt; LOW).
     */
    private String determineWinner(Map<String, Integer> buckets) {
        return buckets.entrySet().stream()
                .max(Comparator
                        .comparingInt(Map.Entry<String, Integer>::getValue)
                        .thenComparingInt(e -> SEVERITY_ORDER.indexOf(e.getKey())))
                .map(Map.Entry::getKey)
                .orElse("MEDIUM");
    }

    // Checks whether the top-2 buckets are within the conflict threshold and publishes an event if so.
    private boolean checkConflict(Map<String, Integer> buckets,
            String winner,
            UUID categoryId,
            String description,
            List<UUID> matchedRuleIds) {

        // Collect scores sorted descending
        List<Integer> sortedScores = buckets.values().stream()
                .sorted(Comparator.reverseOrder())
                .toList();

        if (sortedScores.size() < 2)
            return false;

        int topScore = sortedScores.get(0);
        int secondScore = sortedScores.get(1);

        if (topScore == 0)
            return false; // no rules fired

        boolean conflict = (topScore - secondScore) <= conflictThreshold;

        if (conflict) {
            log.warn("[PriorityConflict] categoryId={} scores={} matchedRules={}",
                    categoryId, buckets, matchedRuleIds);
            eventPublisher.publishEvent(
                    new PriorityConflictEvent(this, categoryId, buckets, matchedRuleIds, description));
        }

        return conflict;
    }

    private PriorityPreviewResponse defaultResponse(String reason) {
        Map<String, Integer> emptyBuckets = new LinkedHashMap<>();
        emptyBuckets.put("CRITICAL", 0);
        emptyBuckets.put("HIGH", 0);
        emptyBuckets.put("MEDIUM", 0);
        emptyBuckets.put("LOW", 0);
        return new PriorityPreviewResponse("MEDIUM", emptyBuckets, false, List.of(), reason);
    }
}
