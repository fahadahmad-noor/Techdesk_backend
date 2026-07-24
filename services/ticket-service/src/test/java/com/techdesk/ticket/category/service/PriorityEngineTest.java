package com.techdesk.ticket.category.service;

import com.techdesk.ticket.ai.service.AiTriageService;
import com.techdesk.ticket.category.dto.response.PriorityPreviewResponse;
import com.techdesk.ticket.category.entity.PriorityRule;
import com.techdesk.ticket.category.entity.TicketCategory;
import com.techdesk.ticket.category.repository.PriorityRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PriorityEngineTest {

    @Mock PriorityRuleRepository ruleRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock AiTriageService aiTriageService;
    @InjectMocks PriorityEngine engine;

    // Every existing test here exercises the keyword rule-engine fallback path, so AI triage
    // is stubbed to "unavailable" (null) uniformly — matches AiTriageService's documented
    // contract of returning null when disabled/unavailable to trigger the rule-based fallback.
    @BeforeEach
    void aiDisabled() {
        lenient().when(aiTriageService.triagePriority(any(), any(), any())).thenReturn(null);
    }

    private final UUID categoryId = UUID.randomUUID();

    /** Sets the @Value field since Mockito doesn't inject it automatically. */
    private void setThreshold(int threshold) {
        ReflectionTestUtils.setField(engine, "conflictThreshold", threshold);
    }

    private TicketCategory mockCategory() {
        return new TicketCategory(categoryId, "Test Category", "desc");
    }

    private PriorityRule rule(String keywords, String dept, String priority, int weight) {
        PriorityRule r = new PriorityRule(UUID.randomUUID(), mockCategory(), keywords, dept, priority, weight);
        return r;
    }

    // Scenario 1: No rules configured default MEDIUM
    @Test
    @DisplayName("No active rules → default MEDIUM with reason")
    void noRules_defaultsMedium() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId)).thenReturn(List.of());

        PriorityPreviewResponse result = engine.evaluate(categoryId, "server is down", null);

        assertThat(result.predictedPriority()).isEqualTo("MEDIUM");
        assertThat(result.defaultReason()).isNotBlank();
        assertThat(result.matchedRuleIds()).isEmpty();
        assertThat(result.conflictDetected()).isFalse();
        verify(eventPublisher, never()).publishEvent(any());
    }

    // Scenario 2: Single rule, keyword matches
    @Test
    @DisplayName("Single matching keyword → rule fires, returns rule's priority")
    void singleRule_keywordMatches_returnsPriority() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("breach,hack", null, "CRITICAL", 20)));

        PriorityPreviewResponse result = engine.evaluate(categoryId, "security breach detected", null);

        assertThat(result.predictedPriority()).isEqualTo("CRITICAL");
        assertThat(result.matchedRuleIds()).hasSize(1);
        assertThat(result.defaultReason()).isNull();
    }

    // Scenario 3: Keyword NOT in description rule does not fire
    @Test
    @DisplayName("Keyword not in description → rule skipped, default MEDIUM")
    void singleRule_keywordNotMatch_defaultsMedium() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("ransomware", null, "CRITICAL", 20)));

        PriorityPreviewResponse result = engine.evaluate(categoryId, "printer not working", null);

        assertThat(result.predictedPriority()).isEqualTo("MEDIUM");
        assertThat(result.defaultReason()).isNotBlank();
        assertThat(result.matchedRuleIds()).isEmpty();
    }

    // Scenario 4: Dept matches rule fires
    @Test
    @DisplayName("Rule reporterDept=Finance, request dept=Finance → rule fires")
    void deptMatches_ruleFires() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("breach", "Finance", "CRITICAL", 25)));

        PriorityPreviewResponse result = engine.evaluate(categoryId, "data breach occurred", "Finance");

        assertThat(result.predictedPriority()).isEqualTo("CRITICAL");
        assertThat(result.matchedRuleIds()).hasSize(1);
    }

    // Scenario 5: Dept does NOT match rule skipped
    @Test
    @DisplayName("Rule reporterDept=Finance, request dept=Engineering → rule skipped")
    void deptNotMatch_ruleSkipped() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("breach", "Finance", "CRITICAL", 25)));

        PriorityPreviewResponse result = engine.evaluate(categoryId, "data breach occurred", "Engineering");

        assertThat(result.predictedPriority()).isEqualTo("MEDIUM");
        assertThat(result.matchedRuleIds()).isEmpty();
    }

    // --- Scenario 6: Null reporterDept on rule = wildcard ---
    @Test
    @DisplayName("Rule reporterDept=null (wildcard) → fires for any department")
    void nullDept_wildcard_alwaysFires() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("down", null, "HIGH", 10)));

        PriorityPreviewResponse result = engine.evaluate(categoryId, "server is down", "HR");

        assertThat(result.predictedPriority()).isEqualTo("HIGH");
    }

    // --- Scenario 7: Compound rule (category implicit + keyword + dept) ---
    @Test
    @DisplayName("Compound: keyword AND dept both match → CRITICAL returned")
    void compoundRule_allConditionsMatch_critical() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("breach", "Finance", "CRITICAL", 30)));

        PriorityPreviewResponse result = engine.evaluate(
                categoryId, "major security breach in finance systems", "Finance");

        assertThat(result.predictedPriority()).isEqualTo("CRITICAL");
        assertThat(result.matchedRuleIds()).hasSize(1);
    }

    // --- Scenario 8: Weighted sum — higher weight wins even if lower priority ---
    @Test
    @DisplayName("Weighted sum: CRITICAL=10, HIGH=25 → HIGH wins")
    void weightedSum_higherWeightWins() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(
                        rule("breach", null, "CRITICAL", 10),
                        rule("slow,outage", null, "HIGH", 25)
                ));

        PriorityPreviewResponse result = engine.evaluate(
                categoryId, "slow network and breach report", null);

        assertThat(result.predictedPriority()).isEqualTo("HIGH");
        assertThat(result.scoreBuckets().get("CRITICAL")).isEqualTo(10);
        assertThat(result.scoreBuckets().get("HIGH")).isEqualTo(25);
    }

    // --- Scenario 9: Conflict — top two within threshold → conflictDetected=true, event published ---
    @Test
    @DisplayName("CRITICAL=30, HIGH=29 (diff=1) → conflict detected, event published")
    void conflict_topTwoWithinThreshold_eventPublished() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(
                        rule("breach", null, "CRITICAL", 30),
                        rule("outage", null, "HIGH", 29)
                ));

        PriorityPreviewResponse result = engine.evaluate(
                categoryId, "breach and outage simultaneously", null);

        assertThat(result.conflictDetected()).isTrue();
        assertThat(result.predictedPriority()).isEqualTo("CRITICAL");
        verify(eventPublisher, times(1)).publishEvent(any(PriorityConflictEvent.class));
    }

    // --- Scenario 10: No conflict when diff is large ---
    @Test
    @DisplayName("CRITICAL=30, HIGH=20 (diff=10) → no conflict, event not published")
    void noConflict_largeDiff_eventNotPublished() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(
                        rule("breach", null, "CRITICAL", 30),
                        rule("slow", null, "HIGH", 20)
                ));

        PriorityPreviewResponse result = engine.evaluate(
                categoryId, "breach and slow response", null);

        assertThat(result.conflictDetected()).isFalse();
        verify(eventPublisher, never()).publishEvent(any());
    }

    // --- Scenario 11: Exact tie → CRITICAL wins by severity precedence, conflict=true ---
    @Test
    @DisplayName("CRITICAL=20, HIGH=20 (exact tie) → CRITICAL wins by severity, conflict=true")
    void exactTie_criticalWinsBySeverity_conflictTrue() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(
                        rule("breach", null, "CRITICAL", 20),
                        rule("outage", null, "HIGH", 20)
                ));

        PriorityPreviewResponse result = engine.evaluate(
                categoryId, "breach and outage", null);

        assertThat(result.predictedPriority()).isEqualTo("CRITICAL");
        assertThat(result.conflictDetected()).isTrue();
        verify(eventPublisher, times(1)).publishEvent(any(PriorityConflictEvent.class));
    }

    // --- Scenario 12: Empty keyword list on rule = wildcard ---
    @Test
    @DisplayName("Empty keywords on rule → fires for any description")
    void emptyKeywords_wildcard_alwaysFires() {
        setThreshold(1);
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("", null, "HIGH", 15)));

        PriorityPreviewResponse result = engine.evaluate(
                categoryId, "completely unrelated issue", null);

        assertThat(result.predictedPriority()).isEqualTo("HIGH");
        assertThat(result.matchedRuleIds()).hasSize(1);
    }

    // --- Scenario 13: Rules present but NONE match → default MEDIUM with reason ---
    @Test
    @DisplayName("Rules present but none match → MEDIUM default with reason")
    void rulesPresentButNoMatch_defaultsMedium() {
        setThreshold(1);
        // Dept mismatch causes rule to not fire
        when(ruleRepository.findByCategoryIdAndIsActiveTrue(categoryId))
                .thenReturn(List.of(rule("breach", "Finance", "CRITICAL", 30)));

        PriorityPreviewResponse result = engine.evaluate(
                categoryId, "data breach in systems", "Engineering");

        assertThat(result.predictedPriority()).isEqualTo("MEDIUM");
        assertThat(result.defaultReason()).isNotBlank();
        assertThat(result.matchedRuleIds()).isEmpty();
    }
}
