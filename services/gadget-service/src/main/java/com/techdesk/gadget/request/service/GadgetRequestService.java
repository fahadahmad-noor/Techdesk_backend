package com.techdesk.gadget.request.service;

import com.techdesk.gadget.request.client.dto.AssetAvailabilityResponse;
import com.techdesk.gadget.request.client.dto.ReserveAssetRequest;
import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.notification.NotificationType;
import com.techdesk.gadget.audit.AuditLogService;
import com.techdesk.gadget.request.client.AssetClient;
import com.techdesk.gadget.request.client.NotificationClient;
import com.techdesk.gadget.request.dto.request.CreateGadgetRequest;
import com.techdesk.gadget.request.dto.request.RejectGadgetRequest;
import com.techdesk.gadget.request.dto.response.GadgetRequestResponse;
import com.techdesk.gadget.request.entity.GadgetRequest;
import com.techdesk.gadget.request.entity.GadgetTypeApprovalRule;
import com.techdesk.gadget.request.exception.ApprovalRuleNotFoundException;
import com.techdesk.gadget.request.exception.GadgetRequestNotFoundException;
import com.techdesk.gadget.request.exception.InvalidGadgetStateException;
import com.techdesk.gadget.request.repository.GadgetRequestRepository;
import com.techdesk.gadget.request.repository.GadgetTypeApprovalRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Core orchestrator for the gadget request workflow.
@Service
public class GadgetRequestService {

    private static final Logger log = LoggerFactory.getLogger(GadgetRequestService.class);

    // Maps gadgets to asset categories for availability checks.
    private static final Map<String, String> GADGET_TO_ASSET_CATEGORY = Map.of(
            "LAPTOP",     "LAPTOP",
            "MONITOR",    "MONITOR",
            "KEYBOARD",   "KEYBOARD",
            "MOUSE",      "MOUSE",
            "HEADPHONES", "HEADPHONES",
            "PRINTER",    "PRINTER",
            "ROUTER",     "ROUTER"
    );

    private final GadgetRequestRepository requestRepository;
    private final GadgetTypeApprovalRuleRepository ruleRepository;
    private final AssetClient assetClient;
    private final NotificationClient notificationClient;
    private final AuditLogService auditLogService;

    public GadgetRequestService(GadgetRequestRepository requestRepository,
                                GadgetTypeApprovalRuleRepository ruleRepository,
                                AssetClient assetClient,
                                NotificationClient notificationClient,
                                AuditLogService auditLogService) {
        this.requestRepository = requestRepository;
        this.ruleRepository = ruleRepository;
        this.assetClient = assetClient;
        this.notificationClient = notificationClient;
        this.auditLogService = auditLogService;
    }

    // --- Public API methods ---

    // Creates a new request and checks if manager approval is required.
    @Transactional
    public GadgetRequestResponse create(CreateGadgetRequest dto) {
        UUID actorId = currentUserId();
        GadgetTypeApprovalRule rule = ruleRepository.findByGadgetType(dto.gadgetType())
                .orElseThrow(() -> new ApprovalRuleNotFoundException(dto.gadgetType()));

        GadgetRequest request = new GadgetRequest(UUID.randomUUID(), actorId, dto.gadgetType(), dto.reason());
        request = requestRepository.save(request);
        audit("GADGET_REQUEST_CREATED", request, null, request.getStatus());
        log.info("Gadget request created id={} type={} employee={}", request.getId(), dto.gadgetType(), actorId);

        if (rule.isRequiresManagerApproval()) {
            String oldStatus = request.moveTo("PENDING_MANAGER_APPROVAL");
            request = requestRepository.save(request);
            audit("GADGET_REQUEST_PENDING_APPROVAL", request, oldStatus, request.getStatus());
            notifySafe(null, NotificationType.GENERAL,
                    "New gadget request awaiting approval",
                    "A " + dto.gadgetType() + " request requires IT Manager approval.");
            log.info("Gadget request {} awaiting manager approval", request.getId());
        } else {
            // Auto-approved path — skip directly to availability check
            String oldStatus = request.moveTo("APPROVED");
            request = requestRepository.save(request);
            audit("GADGET_REQUEST_AUTO_APPROVED", request, oldStatus, request.getStatus());
            log.info("Gadget request {} auto-approved (no manager approval required)", request.getId());
            request = proceedToAvailability(request);
        }

        return GadgetRequestResponse.from(request);
    }

    // Approves request and proceeds to asset check.
    @Transactional
    public GadgetRequestResponse approve(UUID id) {
        GadgetRequest request = load(id);
        guardStatus(request, "PENDING_MANAGER_APPROVAL", "approve");

        UUID actorId = currentUserId();
        String oldStatus = request.approve(actorId);
        request = requestRepository.save(request);
        audit("GADGET_REQUEST_APPROVED", request, oldStatus, request.getStatus());
        log.info("Gadget request {} approved by {}", id, actorId);

        request = proceedToAvailability(request);
        return GadgetRequestResponse.from(request);
    }

    // Rejects request with a mandatory reason.
    @Transactional
    public GadgetRequestResponse reject(UUID id, RejectGadgetRequest dto) {
        GadgetRequest request = load(id);
        guardStatus(request, "PENDING_MANAGER_APPROVAL", "reject");

        UUID actorId = currentUserId();
        String oldStatus = request.reject(actorId, dto.reason());
        request = requestRepository.save(request);
        audit("GADGET_REQUEST_REJECTED", request, oldStatus, request.getStatus());
        log.info("Gadget request {} rejected by {} reason={}", id, actorId, dto.reason());

        notifySafe(request.getEmployeeId(), NotificationType.GADGET_REQUEST_REJECTED,
                "Gadget request rejected",
                "Your " + request.getGadgetType() + " request was rejected: " + dto.reason());

        return GadgetRequestResponse.from(request);
    }

    // Confirms physical gadget handover to employee.
    @Transactional
    public GadgetRequestResponse assign(UUID id) {
        GadgetRequest request = load(id);
        guardStatus(request, "READY_FOR_PICKUP", "assign");

        String oldStatus = request.assignToEmployee();
        request = requestRepository.save(request);
        audit("GADGET_REQUEST_ASSIGNED", request, oldStatus, request.getStatus());
        log.info("Gadget request {} assigned (final handover)", id);

        return GadgetRequestResponse.from(request);
    }

    // Manually retries the asset-availability check for a request stuck in IN_PROCUREMENT.
    // Fixes the "stuck forever" bug: previously the only transition out of IN_PROCUREMENT
    // was cancel() — nothing ever re-checked whether an asset had since become available.
    @Transactional
    public GadgetRequestResponse retryProcurement(UUID id) {
        GadgetRequest request = load(id);
        guardStatus(request, "IN_PROCUREMENT", "retry procurement for");
        request = proceedToAvailability(request);
        return GadgetRequestResponse.from(request);
    }

    // Sweeps every IN_PROCUREMENT request in the current tenant and retries availability.
    // Called by ProcurementRetryJob on a schedule so fulfillment doesn't rely purely on a
    // human noticing new stock and clicking retry. Each request is retried independently —
    // one failure must not abort the sweep. Returns how many moved out of IN_PROCUREMENT.
    @Transactional
    public int retryAllInProcurement() {
        int movedCount = 0;
        for (GadgetRequest request : requestRepository.findByStatus("IN_PROCUREMENT")) {
            try {
                String statusBefore = request.getStatus();
                GadgetRequest updated = proceedToAvailability(request);
                if (!"IN_PROCUREMENT".equals(updated.getStatus())) {
                    movedCount++;
                }
            } catch (Exception ex) {
                log.error("Procurement retry failed for gadget request {}", request.getId(), ex);
            }
        }
        return movedCount;
    }

    // Cancels request from any non-terminal state.
    @Transactional
    public GadgetRequestResponse cancel(UUID id) {
        GadgetRequest request = loadOwned(id);
        if (GadgetRequestStatusMachine.isTerminal(request.getStatus())) {
            throw new InvalidGadgetStateException(
                    "Cannot cancel gadget request in terminal status: " + request.getStatus());
        }

        String oldStatus = request.cancel();
        request = requestRepository.save(request);
        audit("GADGET_REQUEST_CANCELLED", request, oldStatus, request.getStatus());
        log.info("Gadget request {} cancelled from {}", id, oldStatus);

        return GadgetRequestResponse.from(request);
    }

    // Returns request by ID.
    @Transactional(readOnly = true)
    public GadgetRequestResponse get(UUID id) {
        return GadgetRequestResponse.from(loadOwned(id));
    }

    // Lists requests with RBAC scoping.
    @Transactional(readOnly = true)
    public Page<GadgetRequestResponse> list(String status, Pageable pageable) {
        if (isEmployee()) {
            UUID employeeId = currentUserId();
            return requestRepository.findByEmployeeId(employeeId, pageable)
                    .map(GadgetRequestResponse::from);
        }

        if (status != null && !status.isBlank()) {
            return requestRepository.findByStatus(status, pageable)
                    .map(GadgetRequestResponse::from);
        }

        return requestRepository.findAll(pageable)
                .map(GadgetRequestResponse::from);
    }

    // --- Internal workflow methods ---

    // Checks asset availability and routes to pickup or procurement.
    private GadgetRequest proceedToAvailability(GadgetRequest request) {
        String assetCategory = GADGET_TO_ASSET_CATEGORY.get(request.getGadgetType());

        // Types with no asset category (e.g. OTHER) go straight to procurement
        if (assetCategory == null) {
            return routeToProcurement(request);
        }

        try {
            AssetAvailabilityResponse avail = assetClient.checkAvailability(assetCategory);

            if (avail.available()) {
                // Reserve the asset — this is synchronous and transactional
                assetClient.reserve(avail.assetId(), new ReserveAssetRequest(request.getEmployeeId()));
                request.reserveAsset(avail.assetId());
                String oldStatus = request.moveTo("READY_FOR_PICKUP");
                request = requestRepository.save(request);
                audit("GADGET_ASSET_RESERVED", request, oldStatus, request.getStatus());
                log.info("Asset {} reserved for gadget request {}", avail.assetId(), request.getId());

                notifySafe(request.getEmployeeId(), NotificationType.GADGET_REQUEST_APPROVED,
                        "Gadget request approved — ready for pickup",
                        "Your " + request.getGadgetType() + " is ready for pickup.");
            } else {
                request = routeToProcurement(request);
            }
        } catch (Exception ex) {
            // Asset-service communication failure — route to procurement as fallback
            log.error("Asset availability check failed for request {} — routing to procurement",
                    request.getId(), ex);
            request = routeToProcurement(request);
        }

        return request;
    }

    // Routes to procurement if no asset is available. A no-op if the request is already
    // IN_PROCUREMENT (e.g. a retry that still finds no stock) — IN_PROCUREMENT -> IN_PROCUREMENT
    // isn't a legal transition per GadgetRequestStatusMachine, and retrying would otherwise
    // either throw or re-fire the "routed to procurement" notification/audit on every sweep.
    private GadgetRequest routeToProcurement(GadgetRequest request) {
        if ("IN_PROCUREMENT".equals(request.getStatus())) {
            return request;
        }
        String oldStatus = request.moveTo("IN_PROCUREMENT");
        request = requestRepository.save(request);
        audit("GADGET_IN_PROCUREMENT", request, oldStatus, request.getStatus());
        log.info("Gadget request {} routed to procurement", request.getId());

        notifySafe(request.getEmployeeId(), NotificationType.GENERAL,
                "Gadget request in procurement",
                "Your " + request.getGadgetType() + " request is approved but requires procurement.");

        return request;
    }

    // --- Helper methods ---

    private GadgetRequest load(UUID id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new GadgetRequestNotFoundException(
                        "Gadget request not found: " + id));
    }

    // Object-level authorization (fixes gadget-request IDOR): an EMPLOYEE may only read or act on
    // their OWN request. Privileged roles (IT_MANAGER / IT_STAFF / COMPANY_ADMIN) are unrestricted.
    // Throws NotFound (not Forbidden) so a caller cannot confirm another user's request exists.
    private GadgetRequest loadOwned(UUID id) {
        GadgetRequest request = load(id);
        if (isEmployee() && !currentUserId().equals(request.getEmployeeId())) {
            throw new GadgetRequestNotFoundException("Gadget request not found: " + id);
        }
        return request;
    }

    private void guardStatus(GadgetRequest request, String expectedStatus, String operation) {
        if (!request.getStatus().equals(expectedStatus)) {
            throw new InvalidGadgetStateException(
                    "Cannot " + operation + " gadget request — current status is "
                            + request.getStatus() + ", expected " + expectedStatus);
        }
    }

    // Writes audit entry with old and new state for replay.
    private void audit(String action, GadgetRequest request, String oldStatus, String newStatus) {
        String oldValue = oldStatus != null ? "{\"status\":\"" + oldStatus + "\"}" : null;
        String newValue = buildNewValueJson(request, newStatus);
        auditLogService.record(action, "GADGET_REQUEST", request.getId(), oldValue, newValue);
    }

    // Builds JSON capturing post-transition state.
    private String buildNewValueJson(GadgetRequest request, String newStatus) {
        StringBuilder sb = new StringBuilder("{\"status\":\"").append(newStatus).append("\"");
        if (request.getAssetId() != null) {
            sb.append(",\"assetId\":\"").append(request.getAssetId()).append("\"");
        }
        if (request.getRejectionReason() != null) {
            sb.append(",\"rejectionReason\":\"").append(request.getRejectionReason()).append("\"");
        }
        if (request.getApprovedBy() != null) {
            sb.append(",\"approvedBy\":\"").append(request.getApprovedBy()).append("\"");
        }
        sb.append("}");
        return sb.toString();
    }

    // Sends notification asynchronously without blocking.
    private void notifySafe(UUID recipientId, NotificationType type, String title, String message) {
        // notification-service requires a concrete recipient (Notification.userId is NOT NULL) and
        // has no role-broadcast support. Events without a target (e.g. "a manager should look at
        // this") are skipped — managers see pending approvals on their dashboard instead.
        if (recipientId == null) {
            log.info("Skipping recipient-less notification type={} title={}", type, title);
            return;
        }
        try {
            notificationClient.send(new NotificationEventRequest(recipientId, null, type, title, message));
        } catch (Exception ex) {
            log.warn("Failed to send notification type={} title={}: {}", type, title, ex.getMessage());
        }
    }

    private UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Object principal = auth.getPrincipal();
        String userId = (principal instanceof org.springframework.security.core.userdetails.UserDetails user)
                ? user.getUsername()
                : principal.toString();
        return UUID.fromString(userId);
    }

    // Checks if user only has EMPLOYEE role.
    private boolean isEmployee() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return true;

        Set<String> roles = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .collect(java.util.stream.Collectors.toSet());

        // Employee-only: has EMPLOYEE but no admin/manager/staff role
        return roles.contains("EMPLOYEE")
                && !roles.contains("IT_MANAGER")
                && !roles.contains("IT_STAFF")
                && !roles.contains("COMPANY_ADMIN")
                && !roles.contains("SUPER_ADMIN");
    }
}
