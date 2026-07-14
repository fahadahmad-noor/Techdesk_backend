package com.techdesk.ticket.ticket.dto.response;

import com.techdesk.ticket.ticket.entity.TicketComment;

import java.time.LocalDateTime;
import java.util.UUID;

/** Comment summary DTO. */
public record CommentResponse(
        UUID id,
        UUID authorId,
        String commentText,
        boolean isInternal,
        LocalDateTime createdAt
) {
    public static CommentResponse from(TicketComment c) {
        return new CommentResponse(
                c.getId(),
                c.getAuthorId(),
                c.getCommentText(),
                c.isInternal(),
                c.getCreatedAt()
        );
    }
}
