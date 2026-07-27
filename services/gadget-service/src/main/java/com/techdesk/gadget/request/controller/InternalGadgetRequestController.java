package com.techdesk.gadget.request.controller;

import com.techdesk.gadget.request.entity.GadgetRequest;
import com.techdesk.gadget.request.exception.GadgetRequestNotFoundException;
import com.techdesk.gadget.request.repository.GadgetRequestRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

// Internal API for file-service to resolve who can access a gadget request's attachments.
// Not routed through the API gateway — only reachable service-to-service via lb://.
@RestController
@RequestMapping("/internal/gadget-requests")
public class InternalGadgetRequestController {

    private final GadgetRequestRepository gadgetRequestRepository;

    public InternalGadgetRequestController(GadgetRequestRepository gadgetRequestRepository) {
        this.gadgetRequestRepository = gadgetRequestRepository;
    }

    @GetMapping("/{id}/access-info")
    public ResponseEntity<Map<String, Object>> getAccessInfo(@PathVariable UUID id) {
        GadgetRequest request = gadgetRequestRepository.findById(id)
                .orElseThrow(() -> new GadgetRequestNotFoundException("Gadget request not found: " + id));

        return ResponseEntity.ok(Map.of(
                "reporterId", "",
                "assignedTo", "",
                "ownerId",    request.getEmployeeId().toString()
        ));
    }
}
