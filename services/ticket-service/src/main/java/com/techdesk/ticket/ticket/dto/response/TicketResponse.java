package com.techdesk.ticket.ticket.dto.response;

import com.techdesk.ticket.ticket.entity.Ticket;

import java.time.LocalDateTime;
import java.util.UUID;

/** Lightweight ticket summary returned by list endpoints. */
public record TicketResponse(
        UUID id,
        String title,
        String status,
        String priority,
        UUID categoryId,
        String categoryName,
        UUID reporterId,
        UUID assignedTo,
        int version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    /** Factory method */
    public static TicketResponse from(Ticket t) {
        return new TicketResponse(
                t.getId(),
                t.getTitle(),
                t.getStatus(),
                t.getPriority(),
                t.getCategory() != null ? t.getCategory().getId()   : null,
                t.getCategory() != null ? t.getCategory().getName() : null,
                t.getReporterId(),
                t.getAssignedTo(),
                t.getVersion(),
                t.getCreatedAt(),
                t.getUpdatedAt()
        );
    }
}
