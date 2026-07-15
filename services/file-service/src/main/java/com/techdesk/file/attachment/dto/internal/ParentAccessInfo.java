package com.techdesk.file.attachment.dto.internal;

import java.util.UUID;

// Access info returned by ticket-service and gadget-service for download authorization.
// For TICKET: reporterId + assignedTo are populated.
// For GADGET_REQUEST: ownerId is populated.
public record ParentAccessInfo(
        UUID reporterId,
        UUID assignedTo,
        UUID ownerId
) {}
