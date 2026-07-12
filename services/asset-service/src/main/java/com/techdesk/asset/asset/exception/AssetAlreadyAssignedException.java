package com.techdesk.asset.asset.exception;

import java.time.LocalDateTime;

/**
 * Thrown when assigning an asset that is already ASSIGNED (→ 409). The message names the
 * current holder and the date they received it, per the roadmap's detailed-error requirement.
 */
public class AssetAlreadyAssignedException extends RuntimeException {

    public AssetAlreadyAssignedException(String assetTag, String assigneeName, LocalDateTime assignedAt) {
        super(String.format(
                "Asset '%s' is already assigned to %s since %s.",
                assetTag, assigneeName, assignedAt));
    }
}
