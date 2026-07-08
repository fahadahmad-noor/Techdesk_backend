package com.techdesk.ticket.category.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.ticket.category.dto.request.CreateCategoryRequest;
import com.techdesk.ticket.category.dto.request.CreatePriorityRuleRequest;
import com.techdesk.ticket.category.dto.request.PriorityPreviewRequest;
import com.techdesk.ticket.category.dto.response.CategoryResponse;
import com.techdesk.ticket.category.dto.response.PriorityPreviewResponse;
import com.techdesk.ticket.category.dto.response.PriorityRuleResponse;
import com.techdesk.ticket.category.service.PriorityEngine;
import com.techdesk.ticket.category.service.TicketCategoryService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class TicketCategoryController {

    private final TicketCategoryService categoryService;
    private final PriorityEngine priorityEngine;

    public TicketCategoryController(TicketCategoryService categoryService,
                                     PriorityEngine priorityEngine) {
        this.categoryService = categoryService;
        this.priorityEngine = priorityEngine;
    }

    // -------------------------------------------------------------------------
    // Category CRUD
    // -------------------------------------------------------------------------

    @PostMapping("/ticket-categories")
    @RequiresPermission("CATEGORY_MANAGE")
    public ResponseEntity<CategoryResponse> createCategory(
            @Valid @RequestBody CreateCategoryRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.createCategory(req));
    }

    @GetMapping("/ticket-categories")
    public ResponseEntity<Page<CategoryResponse>> listCategories(
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return ResponseEntity.ok(categoryService.listCategories(pageable));
    }

    @GetMapping("/ticket-categories/{id}")
    public ResponseEntity<CategoryResponse> getCategory(@PathVariable UUID id) {
        return ResponseEntity.ok(categoryService.getCategoryById(id));
    }

    // -------------------------------------------------------------------------
    // Priority rule management
    // -------------------------------------------------------------------------

    @PostMapping("/ticket-categories/{id}/priority-rules")
    @RequiresPermission("PRIORITY_RULE_MANAGE")
    public ResponseEntity<PriorityRuleResponse> addRule(
            @PathVariable UUID id,
            @Valid @RequestBody CreatePriorityRuleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryService.addPriorityRule(id, req));
    }

    @GetMapping("/ticket-categories/{id}/priority-rules")
    @RequiresPermission("CATEGORY_MANAGE")
    public ResponseEntity<List<PriorityRuleResponse>> listRules(@PathVariable UUID id) {
        return ResponseEntity.ok(categoryService.listRulesForCategory(id));
    }

    @PatchMapping("/ticket-categories/{id}/priority-rules/{ruleId}/deactivate")
    @RequiresPermission("PRIORITY_RULE_MANAGE")
    public ResponseEntity<Void> deactivateRule(
            @PathVariable UUID id,
            @PathVariable UUID ruleId) {
        categoryService.deactivateRule(id, ruleId);
        return ResponseEntity.noContent().build();
    }

    // -------------------------------------------------------------------------
    // Priority preview — dry-run endpoint
    // Temporarily here; will move to TicketController in Phase 4.3
    // -------------------------------------------------------------------------

    @PostMapping("/tickets/priority-preview")
    public ResponseEntity<PriorityPreviewResponse> priorityPreview(
            @Valid @RequestBody PriorityPreviewRequest req) {
        PriorityPreviewResponse result = priorityEngine.evaluate(
                req.categoryId(), req.description(), req.reporterDept());
        return ResponseEntity.ok(result);
    }
}
