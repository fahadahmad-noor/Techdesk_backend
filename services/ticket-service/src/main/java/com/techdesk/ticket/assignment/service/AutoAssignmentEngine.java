package com.techdesk.ticket.assignment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.ticket.assignment.entity.AssignmentUser;
import com.techdesk.ticket.assignment.entity.StaffSkill;
import com.techdesk.ticket.assignment.repository.AssignmentUserRepository;
import com.techdesk.ticket.assignment.repository.StaffSkillRepository;
import com.techdesk.ticket.category.entity.TicketCategory;
import com.techdesk.ticket.ticket.repository.TicketAssignmentLogRepository;
import com.techdesk.ticket.ticket.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * IT staff auto-assignment engine (roadmap Week 2, section 4.4).
 *
 * <h2>Scoring formula</h2>
 * {@code score = skillMatch*40 + availability*25 + locationMatch*15 - workloadCount*5 + priorityExperience*20}
 * <p>
 * {@code skillMatch}, {@code availability}, {@code locationMatch}, {@code priorityExperience} are each 0 or 1;
 * {@code workloadCount} is the candidate's current count of non-terminal tickets (an unbounded penalty, not
 * a 0/1 flag, since the roadmap describes it as "how many open tickets they already have").
 * <p>
 * This is where the {@link com.techdesk.ticket.category.service.PriorityEngine}'s output feeds into
 * assignment: {@code priorityExperience} checks whether the candidate has previously resolved a ticket
 * at the SAME PRIORITY LEVEL the priority engine just computed for this ticket (e.g. a proven track
 * record on CRITICAL incidents) — deliberately distinct from {@code skillMatch}, which already covers
 * category/skill relevance via the category's {@code requiredSkill}.
 * <p>
 * The algorithm is deterministic: given the same DB state, candidates are always ranked identically —
 * ties are broken by staff id (ascending) rather than iteration/insertion order.
 * <p>
 * Load-balancing fallback: a candidate who has been auto-assigned 3 or more tickets in the last 30 minutes
 * is skipped even if they score highest (logged in the returned breakdown), unless every candidate is in
 * burst — in that case the top scorer is used anyway rather than leaving the ticket unassigned.
 */
@Service
@Transactional(readOnly = true)
public class AutoAssignmentEngine {

    private static final Logger log = LoggerFactory.getLogger(AutoAssignmentEngine.class);

    private static final String IT_STAFF_ROLE = "IT_STAFF";
    private static final String ACTIVE_STATUS = "ACTIVE";

    private static final int SKILL_WEIGHT = 40;
    private static final int AVAILABILITY_WEIGHT = 25;
    private static final int LOCATION_WEIGHT = 15;
    private static final int WORKLOAD_WEIGHT = 5;
    private static final int EXPERIENCE_WEIGHT = 20;

    private static final int BURST_THRESHOLD = 3;
    private static final int BURST_WINDOW_MINUTES = 30;

    private static final Set<String> NON_TERMINAL_STATUSES = Set.of(
            "OPEN", "AUTO_ASSIGNED", "IN_PROGRESS", "WAITING_FOR_EMPLOYEE",
            "WAITING_FOR_APPROVAL", "ESCALATED", "REOPENED");
    private static final Set<String> RESOLVED_STATUSES = Set.of("RESOLVED", "CLOSED");

    private final AssignmentUserRepository userRepository;
    private final StaffSkillRepository staffSkillRepository;
    private final TicketRepository ticketRepository;
    private final TicketAssignmentLogRepository assignmentLogRepository;
    private final ObjectMapper objectMapper;

    public AutoAssignmentEngine(AssignmentUserRepository userRepository,
                                StaffSkillRepository staffSkillRepository,
                                TicketRepository ticketRepository,
                                TicketAssignmentLogRepository assignmentLogRepository,
                                ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.staffSkillRepository = staffSkillRepository;
        this.ticketRepository = ticketRepository;
        this.assignmentLogRepository = assignmentLogRepository;
        this.objectMapper = objectMapper;
    }

    public AssignmentOutcome assign(TicketCategory category, UUID reporterId, String priority) {
        List<AssignmentUser> candidates = userRepository.findByRoleAndStatus(IT_STAFF_ROLE, ACTIVE_STATUS);

        if (candidates.isEmpty()) {
            log.info("No active IT_STAFF available for auto-assignment (category={})", category.getId());
            return new AssignmentOutcome(null, toJson(Map.of(
                    "algorithm", "weighted-score-v1",
                    "noEligibleStaff", true,
                    "reason", "No active IT_STAFF users are configured for this tenant")));
        }

        Set<UUID> candidateIds = candidates.stream().map(AssignmentUser::getId).collect(Collectors.toSet());

        Map<UUID, Set<String>> skillsByStaff = staffSkillRepository.findByIdStaffIdIn(candidateIds).stream()
                .collect(Collectors.groupingBy(StaffSkill::getStaffId,
                        Collectors.mapping(StaffSkill::getSkill, Collectors.toSet())));

        String reporterLocation = userRepository.findById(reporterId)
                .map(AssignmentUser::getLocation)
                .orElse(null);

        List<Map<String, Object>> scored = new ArrayList<>();
        for (AssignmentUser candidate : candidates) {
            scored.add(scoreCandidate(candidate, category, priority, skillsByStaff, reporterLocation));
        }

        // Deterministic ordering: score desc, then staff id asc as a stable tie-break.
        scored.sort(Comparator
                .comparingInt((Map<String, Object> m) -> (Integer) m.get("score")).reversed()
                .thenComparing(m -> m.get("staffId").toString()));

        LocalDateTime burstWindowStart = LocalDateTime.now().minusMinutes(BURST_WINDOW_MINUTES);
        List<Map<String, Object>> skippedForBurst = new ArrayList<>();
        UUID selected = null;
        boolean fallbackAfterBurstSkip = false;

        for (Map<String, Object> candidate : scored) {
            UUID staffId = (UUID) candidate.get("staffId");
            long recentAssignments = assignmentLogRepository
                    .countByAssignedToAndActionAndCreatedAtAfter(staffId, "ASSIGNED", burstWindowStart);

            if (recentAssignments >= BURST_THRESHOLD) {
                skippedForBurst.add(Map.of(
                        "staffId", staffId,
                        "recentAssignments", recentAssignments,
                        "reason", "auto-assignment burst — skipped despite score to avoid overload"));
                log.warn("Auto-assignment burst fallback: skipping staffId={} ({} assignments in last {} min)",
                        staffId, recentAssignments, BURST_WINDOW_MINUTES);
                continue;
            }

            selected = staffId;
            break;
        }

        if (selected == null) {
            // Every candidate is in burst — best effort: use the top score anyway rather than stall the ticket.
            selected = (UUID) scored.get(0).get("staffId");
            fallbackAfterBurstSkip = true;
            log.warn("All {} candidates were burst-skipped; falling back to top-scored staffId={}",
                    scored.size(), selected);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("algorithm", "weighted-score-v1");
        body.put("weights", Map.of(
                "skillMatch", SKILL_WEIGHT,
                "availability", AVAILABILITY_WEIGHT,
                "locationMatch", LOCATION_WEIGHT,
                "workloadPenaltyPerTicket", WORKLOAD_WEIGHT,
                "priorityExperience", EXPERIENCE_WEIGHT));
        body.put("candidates", scored);
        body.put("skippedForBurst", skippedForBurst);
        body.put("fallbackAfterBurstSkip", fallbackAfterBurstSkip);
        body.put("selectedStaffId", selected);

        log.info("Auto-assignment selected staffId={} for category={} ({} candidates, {} burst-skipped)",
                selected, category.getId(), scored.size(), skippedForBurst.size());

        return new AssignmentOutcome(selected, toJson(body));
    }

    private Map<String, Object> scoreCandidate(AssignmentUser candidate,
                                               TicketCategory category,
                                               String priority,
                                               Map<UUID, Set<String>> skillsByStaff,
                                               String reporterLocation) {
        UUID staffId = candidate.getId();

        int skillMatch = matchesRequiredSkill(category.getRequiredSkill(), skillsByStaff.get(staffId)) ? 1 : 0;
        int availability = candidate.isAvailable() ? 1 : 0;
        int locationMatch = (reporterLocation != null && reporterLocation.equalsIgnoreCase(candidate.getLocation())) ? 1 : 0;

        long workloadCount = ticketRepository.countActiveByAssignedTo(staffId, NON_TERMINAL_STATUSES);
        int priorityExperience = ticketRepository.countResolvedByAssignedToAndPriority(
                staffId, priority, RESOLVED_STATUSES) > 0 ? 1 : 0;

        int score = skillMatch * SKILL_WEIGHT
                + availability * AVAILABILITY_WEIGHT
                + locationMatch * LOCATION_WEIGHT
                - (int) (workloadCount * WORKLOAD_WEIGHT)
                + priorityExperience * EXPERIENCE_WEIGHT;

        Map<String, Object> breakdown = new LinkedHashMap<>();
        breakdown.put("staffId", staffId);
        breakdown.put("skillMatch", skillMatch);
        breakdown.put("availability", availability);
        breakdown.put("locationMatch", locationMatch);
        breakdown.put("workloadCount", workloadCount);
        breakdown.put("priorityExperience", priorityExperience);
        breakdown.put("score", score);
        return breakdown;
    }

    // No requiredSkill configured on the category means any staff member qualifies (universal match).
    private boolean matchesRequiredSkill(String requiredSkill, Set<String> staffSkills) {
        if (requiredSkill == null || requiredSkill.isBlank()) {
            return true;
        }
        return staffSkills != null && staffSkills.stream().anyMatch(s -> s.equalsIgnoreCase(requiredSkill));
    }

    private String toJson(Map<String, Object> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception e) {
            log.error("Failed to serialize assignment breakdown", e);
            return "{\"error\":\"failed to serialize assignment breakdown\"}";
        }
    }
}
