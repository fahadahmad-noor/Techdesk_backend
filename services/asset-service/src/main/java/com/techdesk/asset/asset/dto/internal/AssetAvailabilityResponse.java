package com.techdesk.asset.asset.dto.internal;

import java.util.UUID;

// Internal response for gadget-service's availability check.
public record AssetAvailabilityResponse(
        boolean available,
        UUID assetId,
        String category
) {
    public static AssetAvailabilityResponse none(String category) {
        return new AssetAvailabilityResponse(false, null, category);
    }

    public static AssetAvailabilityResponse of(UUID assetId, String category) {
        return new AssetAvailabilityResponse(true, assetId, category);
    }
}
