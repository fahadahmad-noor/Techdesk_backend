package com.techdesk.asset.asset.controller;

import com.techdesk.asset.asset.dto.request.AssignAssetRequest;
import com.techdesk.asset.asset.dto.request.CreateAssetRequest;
import com.techdesk.asset.asset.dto.request.UpdateAssetRequest;
import com.techdesk.asset.asset.dto.response.AssetHistoryResponse;
import com.techdesk.asset.asset.dto.response.AssetResponse;
import com.techdesk.asset.asset.dto.response.AssignableUserResponse;
import com.techdesk.asset.asset.service.AssetService;
import com.techdesk.common.security.RequiresPermission;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

// Asset management REST API.
@RestController
@RequestMapping("/api/assets")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @PostMapping
    @RequiresPermission("ASSET_CREATE")
    public ResponseEntity<AssetResponse> create(@Valid @RequestBody CreateAssetRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assetService.create(req));
    }

    @GetMapping
    @RequiresPermission("ASSET_READ")
    public ResponseEntity<Page<AssetResponse>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(assetService.list(status, category, search, pageable));
    }

    // Assets currently assigned to the authenticated user.
    @GetMapping("/mine")
    @RequiresPermission("ASSET_READ_OWN")
    public ResponseEntity<List<AssetResponse>> myAssets() {
        return ResponseEntity.ok(assetService.listAssignedTo(currentUserId()));
    }

    // Active tenant users for the assign-asset employee picker. Gated on ASSET_ASSIGN (whoever
    // can assign an asset can look up who to assign it to) — no user-service permission needed.
    // Declared before /{id} so "assignable-users" isn't captured as an asset id path variable.
    @GetMapping("/assignable-users")
    @RequiresPermission("ASSET_ASSIGN")
    public ResponseEntity<List<AssignableUserResponse>> assignableUsers() {
        return ResponseEntity.ok(assetService.listAssignableUsers());
    }

    @GetMapping("/{id}")
    @RequiresPermission("ASSET_READ")
    public ResponseEntity<AssetResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(assetService.get(id));
    }

    @GetMapping("/{id}/history")
    @RequiresPermission("ASSET_READ")
    public ResponseEntity<List<AssetHistoryResponse>> history(@PathVariable UUID id) {
        return ResponseEntity.ok(assetService.getHistory(id));
    }

    @PatchMapping("/{id}")
    @RequiresPermission("ASSET_UPDATE")
    public ResponseEntity<AssetResponse> update(@PathVariable UUID id,
                                                @Valid @RequestBody UpdateAssetRequest req) {
        return ResponseEntity.ok(assetService.update(id, req));
    }

    @PatchMapping("/{id}/assign")
    @RequiresPermission("ASSET_ASSIGN")
    public ResponseEntity<AssetResponse> assign(@PathVariable UUID id,
                                                @Valid @RequestBody AssignAssetRequest req) {
        return ResponseEntity.ok(assetService.assign(id, req, currentUserId()));
    }

    @PatchMapping("/{id}/return")
    @RequiresPermission("ASSET_RETURN")
    public ResponseEntity<AssetResponse> unassign(@PathVariable UUID id) {
        return ResponseEntity.ok(assetService.unassign(id));
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("ASSET_DELETE")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        assetService.softDelete(id);
        return ResponseEntity.noContent().build();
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
