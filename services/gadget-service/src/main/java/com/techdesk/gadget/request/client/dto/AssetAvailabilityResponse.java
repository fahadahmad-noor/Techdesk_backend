package com.techdesk.gadget.request.client.dto;

import java.util.UUID;

// Local projection of AssetAvailabilityResponse.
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
