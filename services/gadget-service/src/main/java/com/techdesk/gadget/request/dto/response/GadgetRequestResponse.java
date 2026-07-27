package com.techdesk.gadget.request.dto.response;

import com.techdesk.gadget.request.entity.GadgetRequest;

import java.time.LocalDateTime;
import java.util.UUID;

// Read projection of a gadget request used in API responses.
public record GadgetRequestResponse(
        UUID id,
        UUID employeeId,
        String gadgetType,
        String status,
        String reason,
        UUID approvedBy,
        String rejectionReason,
        UUID assetId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    // Maps the entity to its response projection.
    public static GadgetRequestResponse from(GadgetRequest entity) {
        return new GadgetRequestResponse(
                entity.getId(),
                entity.getEmployeeId(),
                entity.getGadgetType(),
                entity.getStatus(),
                entity.getReason(),
                entity.getApprovedBy(),
                entity.getRejectionReason(),
                entity.getAssetId(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
