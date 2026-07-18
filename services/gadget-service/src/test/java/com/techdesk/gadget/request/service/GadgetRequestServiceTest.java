package com.techdesk.gadget.request.service;

import com.techdesk.gadget.request.client.dto.AssetAvailabilityResponse;
import com.techdesk.gadget.request.client.dto.ReserveAssetRequest;
import com.techdesk.gadget.audit.AuditLogService;
import com.techdesk.gadget.request.client.AssetClient;
import com.techdesk.gadget.request.client.NotificationClient;
import com.techdesk.gadget.request.dto.request.CreateGadgetRequest;
import com.techdesk.gadget.request.dto.request.RejectGadgetRequest;
import com.techdesk.gadget.request.dto.response.GadgetRequestResponse;
import com.techdesk.gadget.request.entity.GadgetRequest;
import com.techdesk.gadget.request.entity.GadgetTypeApprovalRule;
import com.techdesk.gadget.request.exception.ApprovalRuleNotFoundException;
import com.techdesk.gadget.request.exception.InvalidGadgetStateException;
import com.techdesk.gadget.request.repository.GadgetRequestRepository;
import com.techdesk.gadget.request.repository.GadgetTypeApprovalRuleRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Service layer tests verifying workflow paths and status transitions.
@ExtendWith(MockitoExtension.class)
class GadgetRequestServiceTest {

    @Mock GadgetRequestRepository requestRepository;
    @Mock GadgetTypeApprovalRuleRepository ruleRepository;
    @Mock AssetClient assetClient;
    @Mock NotificationClient notificationClient;
    @Mock AuditLogService auditLogService;

    @InjectMocks GadgetRequestService service;

    private final UUID employeeId = UUID.randomUUID();
    private final UUID managerId = UUID.randomUUID();
    private final UUID assetId = UUID.randomUUID();

    @BeforeEach
    void setSecurityContext() {
        setAuthAs(employeeId, "ROLE_EMPLOYEE");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    // Verifies that creating a request that requires approval sets status to pending.

    @Test
    @DisplayName("A: create with approval required → PENDING_MANAGER_APPROVAL, manager notified")
    void create_approvalRequired_pendingManagerApproval() {
        stubRule("LAPTOP", true);
        stubSave();

        GadgetRequestResponse result = service.create(new CreateGadgetRequest("LAPTOP", "Need for development"));

        assertThat(result.status()).isEqualTo("PENDING_MANAGER_APPROVAL");
        assertThat(result.gadgetType()).isEqualTo("LAPTOP");
        verify(auditLogService, times(2)).record(anyString(), eq("GADGET_REQUEST"), any(), any(), any());
        verify(notificationClient, times(1)).send(any());
    }

    // Verifies that auto-approved requests reserve an asset immediately.

    @Test
    @DisplayName("B: create without approval + asset available → READY_FOR_PICKUP, asset reserved")
    void create_noApproval_assetAvailable_readyForPickup() {
        stubRule("MONITOR", false);
        stubSave();
        when(assetClient.checkAvailability("MONITOR"))
                .thenReturn(AssetAvailabilityResponse.of(assetId, "MONITOR"));

        GadgetRequestResponse result = service.create(new CreateGadgetRequest("MONITOR", "Need second monitor"));

        assertThat(result.status()).isEqualTo("READY_FOR_PICKUP");
        assertThat(result.assetId()).isEqualTo(assetId);
        verify(assetClient).reserve(eq(assetId), any(ReserveAssetRequest.class));
    }

    // Verifies routing to procurement if no asset is available for auto-approved requests.

    @Test
    @DisplayName("C: create without approval + no asset available → IN_PROCUREMENT")
    void create_noApproval_noAsset_inProcurement() {
        stubRule("KEYBOARD", false);
        stubSave();
        when(assetClient.checkAvailability("KEYBOARD"))
                .thenReturn(AssetAvailabilityResponse.none("KEYBOARD"));

        GadgetRequestResponse result = service.create(new CreateGadgetRequest("KEYBOARD", "Broken keyboard"));

        assertThat(result.status()).isEqualTo("IN_PROCUREMENT");
    }

    // Verifies reserving an asset when manager approves a request.

    @Test
    @DisplayName("D: approve + asset available → READY_FOR_PICKUP with asset reserved")
    void approve_assetAvailable_readyForPickup() {
        setAuthAs(managerId, "ROLE_IT_MANAGER");
        GadgetRequest request = pendingRequest();
        when(requestRepository.findById(request.getId())).thenReturn(Optional.of(request));
        stubSave();
        when(assetClient.checkAvailability("LAPTOP"))
                .thenReturn(AssetAvailabilityResponse.of(assetId, "LAPTOP"));

        GadgetRequestResponse result = service.approve(request.getId());

        assertThat(result.status()).isEqualTo("READY_FOR_PICKUP");
        assertThat(result.approvedBy()).isEqualTo(managerId);
        verify(assetClient).reserve(eq(assetId), any(ReserveAssetRequest.class));
    }

    // Verifies routing to procurement when manager approves but no asset is available.

    @Test
    @DisplayName("E: approve + no asset available → IN_PROCUREMENT, procurement notified")
    void approve_noAsset_inProcurement() {
        setAuthAs(managerId, "ROLE_IT_MANAGER");
        GadgetRequest request = pendingRequest();
        when(requestRepository.findById(request.getId())).thenReturn(Optional.of(request));
        stubSave();
        when(assetClient.checkAvailability("LAPTOP"))
                .thenReturn(AssetAvailabilityResponse.none("LAPTOP"));

        GadgetRequestResponse result = service.approve(request.getId());

        assertThat(result.status()).isEqualTo("IN_PROCUREMENT");
        assertThat(result.approvedBy()).isEqualTo(managerId);
    }

    // Verifies rejection logic stores the reason and sends notification.

    @Test
    @DisplayName("F: reject → REJECTED with reason stored and employee notified")
    void reject_storesReasonAndNotifies() {
        setAuthAs(managerId, "ROLE_IT_MANAGER");
        GadgetRequest request = pendingRequest();
        when(requestRepository.findById(request.getId())).thenReturn(Optional.of(request));
        stubSave();

        GadgetRequestResponse result = service.reject(request.getId(),
                new RejectGadgetRequest("Budget exceeded for this quarter"));

        assertThat(result.status()).isEqualTo("REJECTED");
        assertThat(result.rejectionReason()).isEqualTo("Budget exceeded for this quarter");
        assertThat(result.approvedBy()).isEqualTo(managerId);
        verify(notificationClient).send(any());
    }

    // Verifies assignment updates status to assigned.

    @Test
    @DisplayName("G: assign from READY_FOR_PICKUP → ASSIGNED")
    void assign_fromReadyForPickup_assigned() {
        UUID staffId = UUID.randomUUID();
        setAuthAs(staffId, "ROLE_IT_STAFF");
        GadgetRequest request = readyForPickupRequest();
        when(requestRepository.findById(request.getId())).thenReturn(Optional.of(request));
        stubSave();

        GadgetRequestResponse result = service.assign(request.getId());

        assertThat(result.status()).isEqualTo("ASSIGNED");
        verify(auditLogService).record(eq("GADGET_REQUEST_ASSIGNED"), eq("GADGET_REQUEST"), any(), any(), any());
    }

    // Verifies exception is thrown when approving from an invalid state.

    @Test
    @DisplayName("H: approve from wrong state throws InvalidGadgetStateException")
    void approve_wrongState_throws() {
        setAuthAs(managerId, "ROLE_IT_MANAGER");
        GadgetRequest request = new GadgetRequest(UUID.randomUUID(), employeeId, "LAPTOP", "test");
        // request is in REQUESTED status, not PENDING_MANAGER_APPROVAL
        when(requestRepository.findById(request.getId())).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.approve(request.getId()))
                .isInstanceOf(InvalidGadgetStateException.class)
                .hasMessageContaining("REQUESTED")
                .hasMessageContaining("PENDING_MANAGER_APPROVAL");
    }

    // Verifies exception is thrown if approval rule is missing.

    @Test
    @DisplayName("I: create with missing approval rule → ApprovalRuleNotFoundException")
    void create_missingRule_throws() {
        when(ruleRepository.findByGadgetType("UNKNOWN_TYPE")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateGadgetRequest("UNKNOWN_TYPE", "test")))
                .isInstanceOf(ApprovalRuleNotFoundException.class)
                .hasMessageContaining("UNKNOWN_TYPE");
    }

    // Verifies that employees only see their own requests.

    @Test
    @DisplayName("J: employee listing returns only their own requests")
    void list_employee_scopedToSelf() {
        GadgetRequest own = new GadgetRequest(UUID.randomUUID(), employeeId, "LAPTOP", "mine");
        Page<GadgetRequest> page = new PageImpl<>(List.of(own));
        when(requestRepository.findByEmployeeId(eq(employeeId), any(Pageable.class))).thenReturn(page);

        Page<GadgetRequestResponse> result = service.list(null, PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).employeeId()).isEqualTo(employeeId);
        verify(requestRepository, never()).findAll(any(Pageable.class));
    }

    // SECURITY (Phase 6.4 review): gadget-request object-level authorization.

    @Test
    @DisplayName("SECURITY: employee cannot READ another employee's gadget request (IDOR)")
    void get_employeeReadingOthersRequest_throwsNotFound() {
        UUID victim = UUID.randomUUID();
        GadgetRequest theirs = new GadgetRequest(UUID.randomUUID(), victim, "LAPTOP", "victim's");
        when(requestRepository.findById(theirs.getId())).thenReturn(Optional.of(theirs));
        // current auth is `employeeId` (set in @BeforeEach), a different employee.

        assertThatThrownBy(() -> service.get(theirs.getId()))
                .isInstanceOf(com.techdesk.gadget.request.exception.GadgetRequestNotFoundException.class);
    }

    @Test
    @DisplayName("SECURITY: employee cannot CANCEL another employee's gadget request (IDOR)")
    void cancel_employeeCancellingOthersRequest_throwsNotFound() {
        UUID victim = UUID.randomUUID();
        GadgetRequest theirs = new GadgetRequest(UUID.randomUUID(), victim, "LAPTOP", "victim's");
        when(requestRepository.findById(theirs.getId())).thenReturn(Optional.of(theirs));

        assertThatThrownBy(() -> service.cancel(theirs.getId()))
                .isInstanceOf(com.techdesk.gadget.request.exception.GadgetRequestNotFoundException.class);
        verify(requestRepository, never()).save(any());
    }

    @Test
    @DisplayName("Employee CAN read their own gadget request")
    void get_employeeReadingOwnRequest_ok() {
        GadgetRequest own = new GadgetRequest(UUID.randomUUID(), employeeId, "LAPTOP", "mine");
        when(requestRepository.findById(own.getId())).thenReturn(Optional.of(own));

        GadgetRequestResponse res = service.get(own.getId());
        assertThat(res.employeeId()).isEqualTo(employeeId);
    }

    @Test
    @DisplayName("Manager CAN read any employee's gadget request")
    void get_managerReadingAnyRequest_ok() {
        setAuthAs(managerId, "ROLE_IT_MANAGER");
        GadgetRequest anyReq = new GadgetRequest(UUID.randomUUID(), UUID.randomUUID(), "LAPTOP", "someone's");
        when(requestRepository.findById(anyReq.getId())).thenReturn(Optional.of(anyReq));

        assertThat(service.get(anyReq.getId())).isNotNull();
    }

    // Helper methods below

    private void setAuthAs(UUID userId, String... roles) {
        var authorities = java.util.Arrays.stream(roles)
                .map(SimpleGrantedAuthority::new)
                .toList();
        var auth = new UsernamePasswordAuthenticationToken(userId.toString(), null, authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void stubRule(String gadgetType, boolean requiresApproval) {
        when(ruleRepository.findByGadgetType(gadgetType))
                .thenReturn(Optional.of(new GadgetTypeApprovalRule(UUID.randomUUID(), gadgetType, requiresApproval)));
    }

    private void stubSave() {
        when(requestRepository.save(any(GadgetRequest.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // Creates a request in pending state.
    private GadgetRequest pendingRequest() {
        GadgetRequest r = new GadgetRequest(UUID.randomUUID(), employeeId, "LAPTOP", "Need laptop");
        r.moveTo("PENDING_MANAGER_APPROVAL");
        return r;
    }

    // Creates a request in ready for pickup state.
    private GadgetRequest readyForPickupRequest() {
        GadgetRequest r = new GadgetRequest(UUID.randomUUID(), employeeId, "LAPTOP", "Need laptop");
        r.moveTo("PENDING_MANAGER_APPROVAL");
        r.approve(managerId);
        r.reserveAsset(assetId);
        r.moveTo("READY_FOR_PICKUP");
        return r;
    }
}
