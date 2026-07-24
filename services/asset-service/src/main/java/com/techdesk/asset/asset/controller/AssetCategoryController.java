package com.techdesk.asset.asset.controller;

import com.techdesk.asset.asset.dto.request.CreateAssetCategoryRequest;
import com.techdesk.asset.asset.dto.response.AssetCategoryResponse;
import com.techdesk.asset.asset.service.AssetCategoryService;
import com.techdesk.common.security.RequiresPermission;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

// Tenant-scoped asset category management. Category creation/deactivation is restricted
// to the same permission as asset creation (COMPANY_ADMIN / SUPER_ADMIN today).
@RestController
@RequestMapping("/api/assets/categories")
public class AssetCategoryController {

    private final AssetCategoryService categoryService;

    public AssetCategoryController(AssetCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    // Active categories only — this is what the Add Asset form should populate its dropdown from.
    // Uses ASSET_READ (not ASSET_VIEW) to match AssetPermissionEvaluator's actual role map —
    // ASSET_VIEW is a DB-seeded permission code (V13) that this service's in-process evaluator
    // never grants to any role, which made this endpoint 403 for everyone.
    @GetMapping
    @RequiresPermission("ASSET_READ")
    public ResponseEntity<List<AssetCategoryResponse>> listActive() {
        return ResponseEntity.ok(categoryService.listActive());
    }

    // Full list including deactivated categories, for the admin management screen.
    @GetMapping("/all")
    @RequiresPermission("ASSET_CREATE")
    public ResponseEntity<List<AssetCategoryResponse>> listAll() {
        return ResponseEntity.ok(categoryService.listAll());
    }

    @PostMapping
    @RequiresPermission("ASSET_CREATE")
    public ResponseEntity<AssetCategoryResponse> create(@Valid @RequestBody CreateAssetCategoryRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.create(req));
    }

    @PatchMapping("/{id}/deactivate")
    @RequiresPermission("ASSET_CREATE")
    public ResponseEntity<Void> deactivate(@PathVariable UUID id) {
        categoryService.deactivate(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/activate")
    @RequiresPermission("ASSET_CREATE")
    public ResponseEntity<Void> activate(@PathVariable UUID id) {
        categoryService.activate(id);
        return ResponseEntity.noContent().build();
    }
}
