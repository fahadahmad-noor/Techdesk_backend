package com.techdesk.asset.asset.dto.response;

import com.techdesk.asset.asset.entity.AssetAssignmentHistory;

import java.time.LocalDateTime;
import java.util.UUID;

/** A single entry in an asset's assignment history. */
public record AssetHistoryResponse(
        UUID id,
        UUID assetId,
        UUID employeeId,
        UUID assignedBy,
        LocalDateTime assignedAt,
        LocalDateTime returnedAt
) {
    public static AssetHistoryResponse from(AssetAssignmentHistory h) {
        return new AssetHistoryResponse(
                h.getId(),
                h.getAssetId(),
                h.getEmployeeId(),
                h.getAssignedBy(),
                h.getAssignedAt(),
                h.getReturnedAt()
        );
    }
}
