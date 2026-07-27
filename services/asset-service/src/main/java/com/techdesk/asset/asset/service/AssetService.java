package com.techdesk.asset.asset.service;

import com.techdesk.asset.asset.dto.request.AssignAssetRequest;
import com.techdesk.asset.asset.dto.request.CreateAssetRequest;
import com.techdesk.asset.asset.dto.request.UpdateAssetRequest;
import com.techdesk.asset.asset.dto.internal.AssetAvailabilityResponse;
import com.techdesk.asset.asset.dto.response.AssetHistoryResponse;
import com.techdesk.asset.asset.dto.response.AssetResponse;
import com.techdesk.asset.asset.dto.response.AssignableUserResponse;
import com.techdesk.asset.asset.entity.Asset;
import com.techdesk.asset.asset.entity.AssetAssignmentHistory;
import com.techdesk.asset.asset.entity.AssetUser;
import com.techdesk.asset.asset.exception.AssetAlreadyAssignedException;
import com.techdesk.asset.asset.exception.AssetConflictException;
import com.techdesk.asset.asset.exception.AssetNotFoundException;
import com.techdesk.asset.asset.client.NotificationClient;
import com.techdesk.asset.asset.repository.AssetAssignmentHistoryRepository;
import com.techdesk.asset.asset.repository.AssetRepository;
import com.techdesk.asset.asset.repository.AssetUserRepository;
import com.techdesk.asset.audit.AuditLogService;
import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.notification.NotificationType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

// Orchestrates the asset lifecycle including CRUD, assignment, and internal operations.
@Service
@Transactional
public class AssetService {

    private static final Logger log = LoggerFactory.getLogger(AssetService.class);
    private static final String ENTITY_TYPE = "ASSET";

    private final AssetRepository assetRepository;
    private final AssetAssignmentHistoryRepository historyRepository;
    private final AssetUserRepository userRepository;
    private final AuditLogService auditLogService;
    private final AssetCategoryService categoryService;
    private final NotificationClient notificationClient;

    public AssetService(AssetRepository assetRepository,
                        AssetAssignmentHistoryRepository historyRepository,
                        AssetUserRepository userRepository,
                        AuditLogService auditLogService,
                        AssetCategoryService categoryService,
                        NotificationClient notificationClient) {
        this.assetRepository = assetRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.categoryService = categoryService;
        this.notificationClient = notificationClient;
    }

    // Create — duplicate-tag guard (G1)
    public AssetResponse create(CreateAssetRequest req) {
        // Fast path: a clean 409 with a helpful message for the common case.
        if (assetRepository.existsByAssetTag(req.assetTag())) {
            throw new AssetConflictException(req.assetTag());
        }
        categoryService.assertActiveCategory(req.category());

        Asset asset = new Asset(
                UUID.randomUUID(),
                req.assetTag(),
                req.name(),
                req.category(),
                req.purchaseDate(),
                req.warrantyExpiry()
        );

        Asset saved;
        try {
            saved = assetRepository.saveAndFlush(asset);
        } catch (DataIntegrityViolationException ex) {
            // Backstop for the TOCTOU race between the check above and the insert
            // (two concurrent creates of the same tag): the DB UNIQUE constraint on
            // asset_tag (V6) is the source of truth — surface it as a 409, not a 500.
            throw new AssetConflictException(req.assetTag());
        }
        auditLogService.record("ASSET_CREATED", ENTITY_TYPE, saved.getId());

        log.info("Asset created id={} tag={} category={}", saved.getId(), saved.getAssetTag(), saved.getCategory());
        return AssetResponse.from(saved);
    }

    // Update non-assignment fields / lifecycle status
    public AssetResponse update(UUID id, UpdateAssetRequest req) {
        Asset asset = loadLive(id);
        if (req.category() != null) {
            categoryService.assertActiveCategory(req.category());
        }
        asset.updateDetails(req.name(), req.category(), req.purchaseDate(), req.warrantyExpiry());
        if (req.status() != null) {
            asset.changeStatus(req.status());
        }
        Asset saved = assetRepository.save(asset);
        auditLogService.record("ASSET_UPDATED", ENTITY_TYPE, saved.getId());
        return AssetResponse.from(saved);
    }

    // Assign — double-assignment guard (G2) with detailed error. Loads under a pessimistic
    // write lock so two concurrent assign requests for the same asset can't both read
    // status=AVAILABLE and both succeed (see G2 race investigation).
    public AssetResponse assign(UUID id, AssignAssetRequest req, UUID actorId) {
        Asset asset = loadLiveForUpdate(id);

        if (asset.isAssigned()) {
            throw buildAlreadyAssigned(asset);
        }

        asset.assignTo(req.employeeId());
        Asset saved = assetRepository.save(asset);
        historyRepository.save(AssetAssignmentHistory.open(saved.getId(), req.employeeId(), actorId));
        auditLogService.record("ASSET_ASSIGNED", ENTITY_TYPE, saved.getId());

        // Let the employee know equipment was assigned to them so it doesn't just silently appear
        // in "My Assets". Best-effort: a notification-service outage must never fail the assign.
        notifyAssignee(req.employeeId(), saved.getName(), saved.getAssetTag());

        log.info("Asset {} assigned to employee {}", saved.getId(), req.employeeId());
        return AssetResponse.from(saved);
    }

    private void notifyAssignee(UUID employeeId, String assetName, String assetTag) {
        try {
            notificationClient.send(new NotificationEventRequest(
                    employeeId, null, NotificationType.GENERAL,
                    "Equipment assigned to you",
                    assetName + " (" + assetTag + ") has been assigned to you and now appears in My Assets."));
        } catch (Exception ex) {
            log.warn("Failed to notify employee {} of asset assignment: {}", employeeId, ex.getMessage());
        }
    }

    // Return — closes the open history row
    public AssetResponse unassign(UUID id) {
        Asset asset = loadLiveForUpdate(id);
        asset.markReturned();
        Asset saved = assetRepository.save(asset);

        historyRepository.findByAssetIdAndReturnedAtIsNull(saved.getId())
                .ifPresent(open -> {
                    open.close();
                    historyRepository.save(open);
                });
        auditLogService.record("ASSET_RETURNED", ENTITY_TYPE, saved.getId());

        log.info("Asset {} returned to stock", saved.getId());
        return AssetResponse.from(saved);
    }

    // Soft delete
    public void softDelete(UUID id) {
        Asset asset = loadLive(id);
        asset.softDelete();
        assetRepository.save(asset);
        auditLogService.record("ASSET_DELETED", ENTITY_TYPE, id);
        log.info("Asset {} soft-deleted", id);
    }

    @Transactional(readOnly = true)
    public Page<AssetResponse> list(String status, String category, String search, Pageable pageable) {
        String cleanSearch = blankToNull(search);
        String searchPattern = cleanSearch != null ? "%" + cleanSearch.toLowerCase(java.util.Locale.ROOT) + "%" : null;
        return assetRepository.search(blankToNull(status), blankToNull(category), searchPattern, pageable).map(AssetResponse::from);
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    @Transactional(readOnly = true)
    public AssetResponse get(UUID id) {
        return AssetResponse.from(loadLive(id));
    }

    @Transactional(readOnly = true)
    public List<AssetResponse> listAssignedTo(UUID employeeId) {
        return assetRepository.findByAssignedToAndDeletedAtIsNull(employeeId).stream()
                .map(AssetResponse::from)
                .toList();
    }

    // Active tenant users for the assign-asset picker — served from asset-service's own read-only
    // users mirror (AssetUser), so no cross-service call or user-service permission is needed.
    @Transactional(readOnly = true)
    public List<AssignableUserResponse> listAssignableUsers() {
        return userRepository.findByStatusOrderByFirstNameAscLastNameAsc("ACTIVE").stream()
                .map(AssignableUserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AssetHistoryResponse> getHistory(UUID id) {
        loadLive(id);   // 404 if the asset doesn't exist in this tenant
        return historyRepository.findByAssetIdOrderByAssignedAtDesc(id).stream()
                .map(AssetHistoryResponse::from)
                .toList();
    }


    // Internal operations for gadget-service (Phase 5.2 consumer)


    @Transactional(readOnly = true)
    public AssetAvailabilityResponse checkAvailability(String category) {
        return assetRepository
                .findFirstByCategoryAndStatusAndDeletedAtIsNull(category, Asset.STATUS_AVAILABLE)
                .map(a -> AssetAvailabilityResponse.of(a.getId(), category))
                .orElseGet(() -> AssetAvailabilityResponse.none(category));
    }

    // Reserves an asset to an employee on behalf of a gadget request.
    public AssetResponse reserve(UUID id, UUID employeeId, UUID actorId) {
        return assign(id, new AssignAssetRequest(employeeId), actorId);
    }


    // Helpers


    private Asset loadLive(UUID id) {
        return assetRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new AssetNotFoundException(id));
    }

    // Same lookup, but under a row lock — used by the check-then-act assign/unassign paths.
    private Asset loadLiveForUpdate(UUID id) {
        return assetRepository.findByIdAndDeletedAtIsNullForUpdate(id)
                .orElseThrow(() -> new AssetNotFoundException(id));
    }

    // Builds a detailed 409 message naming the current holder and assignment date.
    private AssetAlreadyAssignedException buildAlreadyAssigned(Asset asset) {
        String assigneeName = "another employee";
        LocalDateTime assignedAt = null;

        var openRow = historyRepository.findByAssetIdAndReturnedAtIsNull(asset.getId());
        if (openRow.isPresent()) {
            assignedAt = openRow.get().getAssignedAt();
            assigneeName = userRepository.findById(openRow.get().getEmployeeId())
                    .map(AssetUser::getFullName)
                    .orElse(assigneeName);
        } else if (asset.getAssignedTo() != null) {
            assigneeName = userRepository.findById(asset.getAssignedTo())
                    .map(AssetUser::getFullName)
                    .orElse(assigneeName);
        }
        return new AssetAlreadyAssignedException(asset.getAssetTag(), assigneeName, assignedAt);
    }
}
