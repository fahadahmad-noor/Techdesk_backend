package com.techdesk.ticket.ticket.dto.response;

import com.techdesk.ticket.ticket.entity.TicketAssignmentLog;

import java.time.LocalDateTime;
import java.util.UUID;

/** Assignment log entry DTO */
public record AssignmentLogResponse(
        UUID id,
        UUID assignedTo,
        UUID assignedBy,
        String action,
        String reasonJson,
        LocalDateTime createdAt
) {
    public static AssignmentLogResponse from(TicketAssignmentLog log) {
        return new AssignmentLogResponse(
                log.getId(),
                log.getAssignedTo(),
                log.getAssignedBy(),
                log.getAction(),
                log.getReasonJson(),
                log.getCreatedAt()
        );
    }
}
