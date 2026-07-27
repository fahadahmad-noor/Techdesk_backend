package com.techdesk.gadget.request.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.common.audit.AuditEvent;
import com.techdesk.gadget.request.client.dto.AssetAvailabilityResponse;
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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

/**
 * Phase 5.2 — Roadmap Task 20 CHALLENGE (adapted for the Phase 6.3 event-driven audit trail).
 *
 * <p>Drives a gadget request through its full lifecycle (create → approve → reserve asset → assign)
 * and asserts that the exact decision timeline — action, actor, and old/new state per transition —
 * can be reconstructed from the ordered stream of published {@link AuditEvent}s. In production these
 * same events are HMAC-signed and persisted asynchronously to public.audit_logs by the shared
 * AuditLogListener; here we capture them synchronously to assert the narrative has no gaps.</p>
 */
@SpringBootTest(properties = "audit.hmac.secret=test-audit-hmac-secret")
@ActiveProfiles("test")
@DisabledIfSystemProperty(named = "skipITs", matches = "true")
class GadgetRequestAuditReplayTest {

    // Collects the published audit timeline synchronously (a plain @EventListener runs on the
    // publishing thread), independent of the async writer that persists to the database.
    @TestConfiguration
    static class AuditCaptureConfig {
        final List<AuditEvent> events = new CopyOnWriteArrayList<>();

        @Bean
        AuditEventCollector auditEventCollector() {
            return new AuditEventCollector(events);
        }
    }

    static class AuditEventCollector {
        private final List<AuditEvent> events;
        AuditEventCollector(List<AuditEvent> events) { this.events = events; }

        @EventListener
        void on(AuditEvent e) { events.add(e); }
    }

    @Autowired GadgetRequestService gadgetRequestService;
    @Autowired GadgetTypeApprovalRuleRepository ruleRepository;
    @Autowired ObjectMapper objectMapper;
    @Autowired AuditCaptureConfig auditCapture;

    @MockBean AssetClient assetClient;
    @MockBean NotificationClient notificationClient;

    private final UUID employeeId = UUID.randomUUID();
    private final UUID managerId = UUID.randomUUID();
    private final UUID staffId = UUID.randomUUID();
    private final UUID assetId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        auditCapture.events.clear();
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

        // --- REPLAY ASSERTIONS (from the ordered audit event stream) ---

        List<AuditEvent> timeline = auditCapture.events.stream()
                .filter(e -> "GADGET_REQUEST".equals(e.entityType()))
                .filter(e -> requestId.equals(e.entityId()))
                .toList();

        // We expect exactly 5 transitions for this happy-path workflow:
        // CREATED, PENDING_APPROVAL, APPROVED, ASSET_RESERVED, ASSIGNED
        assertThat(timeline).hasSize(5);

        // Transition 1: Initial creation
        AuditEvent t1 = timeline.get(0);
        assertThat(t1.action()).isEqualTo("GADGET_REQUEST_CREATED");
        assertThat(t1.actorId()).isEqualTo(employeeId);
        assertThat(t1.oldValue()).isNull();
        assertNewState(t1, "REQUESTED", null);

        // Transition 2: Rule triggered → PENDING_MANAGER_APPROVAL
        AuditEvent t2 = timeline.get(1);
        assertThat(t2.action()).isEqualTo("GADGET_REQUEST_PENDING_APPROVAL");
        assertThat(t2.actorId()).isEqualTo(employeeId);
        assertOldState(t2, "REQUESTED");
        assertNewState(t2, "PENDING_MANAGER_APPROVAL", null);

        // Transition 3: IT Manager approves
        AuditEvent t3 = timeline.get(2);
        assertThat(t3.action()).isEqualTo("GADGET_REQUEST_APPROVED");
        assertThat(t3.actorId()).isEqualTo(managerId); // Replay proves WHO approved it
        assertOldState(t3, "PENDING_MANAGER_APPROVAL");
        assertNewState(t3, "APPROVED", null); // Asset not yet reserved in this exact tick

        // Transition 4: Asset reserved from asset-service
        AuditEvent t4 = timeline.get(3);
        assertThat(t4.action()).isEqualTo("GADGET_ASSET_RESERVED");
        assertThat(t4.actorId()).isEqualTo(managerId); // Action is still in manager's transaction
        assertOldState(t4, "APPROVED");
        assertNewState(t4, "READY_FOR_PICKUP", assetId); // Replay proves WHICH asset was locked

        // Transition 5: IT Staff confirms handover
        AuditEvent t5 = timeline.get(4);
        assertThat(t5.action()).isEqualTo("GADGET_REQUEST_ASSIGNED");
        assertThat(t5.actorId()).isEqualTo(staffId); // Replay proves WHO handed it over
        assertOldState(t5, "READY_FOR_PICKUP");
        assertNewState(t5, "ASSIGNED", assetId);

        // Guarantee proven: we reconstructed the exact narrative, actors, and asset ID
        // solely from the audit event stream, meeting the Task 20 requirement.
    }

    // --- Helpers to parse the JSON old/new value payloads ---

    private void assertOldState(AuditEvent e, String expectedStatus) throws Exception {
        JsonNode node = objectMapper.readTree(e.oldValue());
        assertThat(node.get("status").asText()).isEqualTo(expectedStatus);
    }

    private void assertNewState(AuditEvent e, String expectedStatus, UUID expectedAssetId) throws Exception {
        JsonNode node = objectMapper.readTree(e.newValue());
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
