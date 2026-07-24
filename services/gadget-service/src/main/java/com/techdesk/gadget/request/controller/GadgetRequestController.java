package com.techdesk.gadget.request.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.gadget.request.dto.request.CreateGadgetRequest;
import com.techdesk.gadget.request.dto.request.RejectGadgetRequest;
import com.techdesk.gadget.request.dto.response.GadgetRequestResponse;
import com.techdesk.gadget.request.service.GadgetRequestService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

// REST API for managing gadget requests.
@RestController
@RequestMapping("/api/gadget-requests")
public class GadgetRequestController {

    private final GadgetRequestService gadgetRequestService;

    public GadgetRequestController(GadgetRequestService gadgetRequestService) {
        this.gadgetRequestService = gadgetRequestService;
    }

    @PostMapping
    @RequiresPermission("GADGET_REQUEST_CREATE")
    public ResponseEntity<GadgetRequestResponse> create(@Valid @RequestBody CreateGadgetRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(gadgetRequestService.create(req));
    }

    // Lists requests based on user roles and permissions.
    @GetMapping
    @RequiresPermission("GADGET_REQUEST_READ")
    public ResponseEntity<Page<GadgetRequestResponse>> list(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(gadgetRequestService.list(status, pageable));
    }

    @GetMapping("/{id}")
    @RequiresPermission("GADGET_REQUEST_READ")
    public ResponseEntity<GadgetRequestResponse> get(@PathVariable UUID id) {
        return ResponseEntity.ok(gadgetRequestService.get(id));
    }

    @PatchMapping("/{id}/approve")
    @RequiresPermission("GADGET_REQUEST_APPROVE")
    public ResponseEntity<GadgetRequestResponse> approve(@PathVariable UUID id) {
        return ResponseEntity.ok(gadgetRequestService.approve(id));
    }

    @PatchMapping("/{id}/reject")
    @RequiresPermission("GADGET_REQUEST_REJECT")
    public ResponseEntity<GadgetRequestResponse> reject(@PathVariable UUID id,
                                                         @Valid @RequestBody RejectGadgetRequest req) {
        return ResponseEntity.ok(gadgetRequestService.reject(id, req));
    }

    @PatchMapping("/{id}/assign")
    @RequiresPermission("GADGET_REQUEST_ASSIGN")
    public ResponseEntity<GadgetRequestResponse> assign(@PathVariable UUID id) {
        return ResponseEntity.ok(gadgetRequestService.assign(id));
    }

    @PatchMapping("/{id}/cancel")
    @RequiresPermission("GADGET_REQUEST_READ")
    public ResponseEntity<GadgetRequestResponse> cancel(@PathVariable UUID id) {
        return ResponseEntity.ok(gadgetRequestService.cancel(id));
    }

    // Manually re-checks asset availability for a request stuck in IN_PROCUREMENT — lets IT
    // staff/managers fulfil it as soon as stock arrives instead of waiting for the nightly sweep.
    @PatchMapping("/{id}/retry-procurement")
    @RequiresPermission("GADGET_REQUEST_APPROVE")
    public ResponseEntity<GadgetRequestResponse> retryProcurement(@PathVariable UUID id) {
        return ResponseEntity.ok(gadgetRequestService.retryProcurement(id));
    }
}
