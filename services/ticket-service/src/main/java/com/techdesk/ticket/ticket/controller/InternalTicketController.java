package com.techdesk.ticket.ticket.controller;

import com.techdesk.ticket.ticket.entity.Ticket;
import com.techdesk.ticket.ticket.exception.TicketNotFoundException;
import com.techdesk.ticket.ticket.repository.TicketRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

// Internal API for file-service to resolve who can access a ticket's attachments.
// Not routed through the API gateway — only reachable service-to-service via lb://.
@RestController
@RequestMapping("/internal/tickets")
public class InternalTicketController {

    private final TicketRepository ticketRepository;

    public InternalTicketController(TicketRepository ticketRepository) {
        this.ticketRepository = ticketRepository;
    }

    @GetMapping("/{id}/access-info")
    public ResponseEntity<Map<String, Object>> getAccessInfo(@PathVariable UUID id) {
        Ticket ticket = ticketRepository.findById(id)
                .orElseThrow(() -> new TicketNotFoundException(id));

        return ResponseEntity.ok(Map.of(
                "reporterId",  ticket.getReporterId() != null ? ticket.getReporterId() : "",
                "assignedTo",  ticket.getAssignedTo() != null ? ticket.getAssignedTo() : "",
                "ownerId",     ""
        ));
    }
}
