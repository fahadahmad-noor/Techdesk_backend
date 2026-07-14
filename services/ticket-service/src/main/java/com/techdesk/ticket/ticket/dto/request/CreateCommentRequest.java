package com.techdesk.ticket.ticket.dto.request;

import jakarta.validation.constraints.NotBlank;

/** Request body for POST /api/tickets/{id}/comments. */
public record CreateCommentRequest(

        @NotBlank(message = "Comment text must not be blank")
        String commentText,

        /** When true, the comment is visible only to IT staff and managers. Defaults to false. */
        boolean isInternal
) {}
