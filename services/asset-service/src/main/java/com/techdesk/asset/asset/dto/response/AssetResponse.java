package com.techdesk.asset.asset.dto.response;

import com.techdesk.asset.asset.entity.Asset;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Asset representation returned by the REST API. */
public record AssetResponse(
        UUID id,
        String assetTag,
        String name,
        String category,
        String status,
        UUID assignedTo,
        LocalDate purchaseDate,
        LocalDate warrantyExpiry,
        LocalDateTime createdAt
) {
    public static AssetResponse from(Asset a) {
        return new AssetResponse(
                a.getId(),
                a.getAssetTag(),
                a.getName(),
                a.getCategory(),
                a.getStatus(),
                a.getAssignedTo(),
                a.getPurchaseDate(),
                a.getWarrantyExpiry(),
                a.getCreatedAt()
        );
    }
}
