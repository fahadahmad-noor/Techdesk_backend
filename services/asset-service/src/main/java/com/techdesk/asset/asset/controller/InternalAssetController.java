package com.techdesk.asset.asset.controller;

import com.techdesk.asset.asset.dto.internal.AssetAvailabilityResponse;
import com.techdesk.asset.asset.dto.internal.ReserveAssetRequest;
import com.techdesk.asset.asset.dto.response.AssetResponse;
import com.techdesk.asset.asset.service.AssetService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

// Internal API for gadget-service, enforcing the ownership boundary.
@RestController
@RequestMapping("/internal/assets")
public class InternalAssetController {

    private final AssetService assetService;

    public InternalAssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping("/availability")
    public ResponseEntity<AssetAvailabilityResponse> availability(@RequestParam String category) {
        return ResponseEntity.ok(assetService.checkAvailability(category));
    }

    @PostMapping("/{id}/reserve")
    public ResponseEntity<AssetResponse> reserve(@PathVariable UUID id,
                                                 @Valid @RequestBody ReserveAssetRequest req) {
        return ResponseEntity.ok(assetService.reserve(id, req.employeeId(), currentUserId()));
    }

    private UUID currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            return null;
        }
        Object principal = auth.getPrincipal();
        String userId = (principal instanceof org.springframework.security.core.userdetails.UserDetails user)
                ? user.getUsername()
                : principal.toString();
        try {
            return UUID.fromString(userId);
        } catch (Exception ex) {
            return null;
        }
    }
}
