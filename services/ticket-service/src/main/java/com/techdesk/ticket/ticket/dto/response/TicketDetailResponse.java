package com.techdesk.ticket.ticket.dto.response;

import com.techdesk.ticket.ticket.entity.Ticket;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Full ticket detail returned by GET /api/tickets/{id}. */
public record TicketDetailResponse(
        UUID id,
        String title,
        String description,
        String status,
        String priority,
        UUID categoryId,
        String categoryName,
        UUID reporterId,
        UUID assignedTo,
        boolean isSlaBreached,
        LocalDateTime slaDueAt,
        int version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<CommentResponse> comments,
        List<AssignmentLogResponse> assignmentHistory
) {
    /** Factory method */
    public static TicketDetailResponse from(Ticket t,
                                            List<CommentResponse> comments,
                                            List<AssignmentLogResponse> history) {
        return new TicketDetailResponse(
                t.getId(),
                t.getTitle(),
                t.getDescription(),
                t.getStatus(),
                t.getPriority(),
                t.getCategory() != null ? t.getCategory().getId()   : null,
                t.getCategory() != null ? t.getCategory().getName() : null,
                t.getReporterId(),
                t.getAssignedTo(),
                t.isSlaBreached(),
                t.getSlaDueAt(),
                t.getVersion(),
                t.getCreatedAt(),
                t.getUpdatedAt(),
                comments,
                history
        );
    }
}
