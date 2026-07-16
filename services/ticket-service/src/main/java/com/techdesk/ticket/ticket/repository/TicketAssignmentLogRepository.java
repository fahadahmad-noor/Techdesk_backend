package com.techdesk.ticket.ticket.repository;

import com.techdesk.ticket.ticket.entity.TicketAssignmentLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface TicketAssignmentLogRepository extends JpaRepository<TicketAssignmentLog, UUID> {

    /** Full history for a ticket, ordered chronologically */
    List<TicketAssignmentLog> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);

    /** Auto-assignment burst count — how many times this staff member was auto-assigned since {@code since}. */
    long countByAssignedToAndActionAndCreatedAtAfter(UUID assignedTo, String action, LocalDateTime since);
}
