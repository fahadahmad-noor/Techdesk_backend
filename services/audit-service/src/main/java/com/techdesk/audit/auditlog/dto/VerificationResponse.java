package com.techdesk.audit.auditlog.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Result of an integrity sweep: how many rows were checked in the window and which ones failed
 * HMAC re-verification (i.e. were tampered with, or predate the signed-audit era).
 */
public record VerificationResponse(
        LocalDateTime fromInclusive,
        LocalDateTime toInclusive,
        long totalChecked,
        long tamperedCount,
        List<UUID> tamperedRecordIds
) {
}
