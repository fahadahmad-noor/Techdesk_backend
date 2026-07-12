package com.techdesk.ticket.category.dto.response;

import com.techdesk.ticket.category.entity.TicketCategory;

import java.time.LocalDateTime;
import java.util.UUID;

public record CategoryResponse(
        UUID id,
        String name,
        String description,
        String requiredSkill,
        LocalDateTime createdAt
) {
    public static CategoryResponse from(TicketCategory c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription(), c.getRequiredSkill(), c.getCreatedAt());
    }
}
