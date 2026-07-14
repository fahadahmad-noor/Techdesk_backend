package com.techdesk.gadget.request.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.gadget.request.client.dto.AssetAvailabilityResponse;
import com.techdesk.gadget.audit.AuditLog;
import com.techdesk.gadget.audit.AuditLogRepository;
import com.techdesk.gadget.request.client.AssetClient;
import com.techdesk.gadget.request.client.NotificationClient;
import com.techdesk.gadget.request.dto.request.CreateGadgetRequest;
import com.techdesk.gadget.request.dto.response.GadgetRequestResponse;
import com.techdesk.gadget.request.entity.GadgetTypeApprovalRule;
import com.techdesk.gadget.request.repository.GadgetTypeApprovalRuleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

/**
 * Phase 5.2 — Roadmap Task 20 CHALLENGE.
 *
 * <p>Integration test verifying the audit replay guarantee. Drives a gadget request
 * through its full lifecycle (create → approve → reserve asset → assign) and asserts
 * that the exact decision timeline can be reconstructed solely from the audit_logs table,
 * with no gaps in the narrative.
 */
@SpringBootTest
@ActiveProfiles("test")
class GadgetRequestAuditReplayTest {

    @Autowired GadgetRequestService gadgetRequestService;
    @Autowired AuditLogRepository auditLogRepository;
    @Autowired GadgetTypeApprovalRuleRepository ruleRepository;
    @Autowired ObjectMapper objectMapper;

    @MockBean AssetClient assetClient;
    @MockBean NotificationClient notificationClient;

    private final UUID employeeId = UUID.randomUUID();
    private final UUID managerId = UUID.randomUUID();
    private final UUID staffId = UUID.randomUUID();
    private final UUID assetId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        ruleRepository.deleteAll();

        // Seed the LAPTOP rule requiring manager approval
        ruleRepository.save(new GadgetTypeApprovalRule(UUID.randomUUID(), "LAPTOP", true));

        // Stub external clients (best-effort / synchronous boundary)
        doNothing().when(notificationClient).send(any());
        when(assetClient.checkAvailability("LAPTOP"))
                .thenReturn(AssetAvailabilityResponse.of(assetId, "LAPTOP"));
        doNothing().when(assetClient).reserve(eq(assetId), any());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Task 20 Challenge: Full workflow audit timeline can be reconstructed without gaps")
    void fullWorkflow_auditReplay_guaranteesTimeline() throws Exception {
        // 1. Employee creates request
        setAuthAs(employeeId, "ROLE_EMPLOYEE");
        GadgetRequestResponse request = gadgetRequestService.create(new CreateGadgetRequest("LAPTOP", "New hire"));
        UUID requestId = request.id();

        // 2. IT Manager approves it (synchronously reserves asset)
        setAuthAs(managerId, "ROLE_IT_MANAGER");
        gadgetRequestService.approve(requestId);

        // 3. IT Staff assigns the physical gadget to the employee
        setAuthAs(staffId, "ROLE_IT_STAFF");
        gadgetRequestService.assign(requestId);

        // --- REPLAY ASSERTIONS ---

        // Read the timeline from the database, strictly ordered by timestamp
        List<AuditLog> timeline = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByTimestampAsc("GADGET_REQUEST", requestId);

        // We expect exactly 4 transitions for this happy-path workflow:
        // CREATE, PENDING_APPROVAL, APPROVED, ASSET_RESERVED, ASSIGNED
        // (Wait, create is 2 writes: CREATED then PENDING. approve is 2 writes: APPROVED then RESERVED. Total 5)
        assertThat(timeline).hasSize(5);

        // Transition 1: Initial creation
        AuditLog t1 = timeline.get(0);
        assertThat(t1.getAction()).isEqualTo("GADGET_REQUEST_CREATED");
        assertThat(t1.getActorId()).isEqualTo(employeeId);
        assertThat(t1.getOldValue()).isNull();
        assertNewState(t1, "REQUESTED", null);

        // Transition 2: Rule triggered → PENDING_MANAGER_APPROVAL
        AuditLog t2 = timeline.get(1);
        assertThat(t2.getAction()).isEqualTo("GADGET_REQUEST_PENDING_APPROVAL");
        assertThat(t2.getActorId()).isEqualTo(employeeId);
        assertOldState(t2, "REQUESTED");
        assertNewState(t2, "PENDING_MANAGER_APPROVAL", null);

        // Transition 3: IT Manager approves
        AuditLog t3 = timeline.get(2);
        assertThat(t3.getAction()).isEqualTo("GADGET_REQUEST_APPROVED");
        assertThat(t3.getActorId()).isEqualTo(managerId); // Replay proves WHO approved it
        assertOldState(t3, "PENDING_MANAGER_APPROVAL");
        assertNewState(t3, "APPROVED", null); // Asset not yet reserved in this exact tick

        // Transition 4: Asset reserved from asset-service
        AuditLog t4 = timeline.get(3);
        assertThat(t4.getAction()).isEqualTo("GADGET_ASSET_RESERVED");
        assertThat(t4.getActorId()).isEqualTo(managerId); // Action is still in manager's transaction
        assertOldState(t4, "APPROVED");
        assertNewState(t4, "READY_FOR_PICKUP", assetId); // Replay proves WHICH asset was locked

        // Transition 5: IT Staff confirms handover
        AuditLog t5 = timeline.get(4);
        assertThat(t5.getAction()).isEqualTo("GADGET_REQUEST_ASSIGNED");
        assertThat(t5.getActorId()).isEqualTo(staffId); // Replay proves WHO handed it over
        assertOldState(t5, "READY_FOR_PICKUP");
        assertNewState(t5, "ASSIGNED", assetId);

        // Guarantee proven: we reconstructed the exact narrative, actors, and asset ID
        // solely from the audit log table, meeting the Task 20 requirement.
    }

    // --- Helpers to parse JSONB/TEXT columns ---

    private void assertOldState(AuditLog log, String expectedStatus) throws Exception {
        JsonNode node = objectMapper.readTree(log.getOldValue());
        assertThat(node.get("status").asText()).isEqualTo(expectedStatus);
    }

    private void assertNewState(AuditLog log, String expectedStatus, UUID expectedAssetId) throws Exception {
        JsonNode node = objectMapper.readTree(log.getNewValue());
        assertThat(node.get("status").asText()).isEqualTo(expectedStatus);

        if (expectedAssetId != null) {
            assertThat(node.get("assetId").asText()).isEqualTo(expectedAssetId.toString());
        } else {
            assertThat(node.has("assetId")).isFalse();
        }
    }

    private void setAuthAs(UUID userId, String role) {
        var auth = new UsernamePasswordAuthenticationToken(userId.toString(), null,
                List.of(new SimpleGrantedAuthority(role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
