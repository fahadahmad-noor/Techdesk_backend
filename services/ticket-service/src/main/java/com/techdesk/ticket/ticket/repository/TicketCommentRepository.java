package com.techdesk.ticket.ticket.repository;

import com.techdesk.ticket.ticket.entity.TicketComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TicketCommentRepository extends JpaRepository<TicketComment, UUID> {

    /** Returns all comments for a ticket ordered chronologically. */
    List<TicketComment> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);
}
