package com.techdesk.ticket.assignment.service;

import java.util.UUID;

/**
 * Result of one auto-assignment run: the chosen staff member (if any) and a
 * fully-populated JSON breakdown suitable for persisting in
 * {@code ticket_assignment_logs.reason_json} and for the
 * {@code GET /api/tickets/{id}/assignment-explanation} endpoint.
 */
public record AssignmentOutcome(UUID assignedStaffId, String reasonJson) {

    public boolean isAssigned() {
        return assignedStaffId != null;
    }
}
