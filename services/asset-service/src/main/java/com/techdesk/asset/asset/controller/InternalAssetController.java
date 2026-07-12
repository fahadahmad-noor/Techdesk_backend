package com.techdesk.asset.asset.controller;

import com.techdesk.asset.asset.dto.internal.AssetAvailabilityResponse;
import com.techdesk.asset.asset.dto.internal.ReserveAssetRequest;
import com.techdesk.asset.asset.dto.response.AssetResponse;
import com.techdesk.asset.asset.service.AssetService;
import com.techdesk.common.security.RequiresPermission;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Internal, non-gateway-routed API for gadget-service (Phase 5.2). Reachable only
 * service-to-service via {@code lb://asset-service}; the gateway does not expose
 * {@code /internal/**}. Enforces the ownership boundary — gadget-service asks asset-service
 * about availability/reservation rather than reading the assets table directly.
 */
@RestController
@RequestMapping("/internal/assets")
public class InternalAssetController {

    private final AssetService assetService;

    public InternalAssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping("/availability")
    @RequiresPermission("ASSET_READ")
    public ResponseEntity<AssetAvailabilityResponse> availability(@RequestParam String category) {
        return ResponseEntity.ok(assetService.checkAvailability(category));
    }

    @PostMapping("/{id}/reserve")
    @RequiresPermission("ASSET_ASSIGN")
    public ResponseEntity<AssetResponse> reserve(@PathVariable UUID id,
                                                 @Valid @RequestBody ReserveAssetRequest req) {
        return ResponseEntity.ok(assetService.reserve(id, req.employeeId(), currentUserId()));
    }

    private UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Object principal = auth.getPrincipal();
        String userId = (principal instanceof org.springframework.security.core.userdetails.UserDetails user)
                ? user.getUsername()
                : principal.toString();
        return UUID.fromString(userId);
    }
}
