package com.techdesk.asset.asset.exception;

import java.time.LocalDateTime;

// Thrown when assigning an asset that is already ASSIGNED.
public class AssetAlreadyAssignedException extends RuntimeException {

    public AssetAlreadyAssignedException(String assetTag, String assigneeName, LocalDateTime assignedAt) {
        super(String.format(
                "Asset '%s' is already assigned to %s since %s.",
                assetTag, assigneeName, assignedAt));
    }
}
