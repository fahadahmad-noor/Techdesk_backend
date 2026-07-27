package com.techdesk.ticket.ticket.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.ticket.ticket.dto.request.CreateCommentRequest;
import com.techdesk.ticket.ticket.dto.request.CreateTicketRequest;
import com.techdesk.ticket.ticket.dto.request.UpdateTicketStatusRequest;
import com.techdesk.ticket.ticket.dto.response.AssignmentLogResponse;
import com.techdesk.ticket.ticket.dto.response.CommentResponse;
import com.techdesk.ticket.ticket.dto.response.TicketDetailResponse;
import com.techdesk.ticket.ticket.dto.response.TicketResponse;
import com.techdesk.ticket.ticket.service.TicketService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Ticket REST controller */
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }


    // Create ticket


    @PostMapping
    @RequiresPermission("TICKET_CREATE")
    public ResponseEntity<TicketResponse> createTicket(
            @Valid @RequestBody CreateTicketRequest req) {
        Authentication auth    = getAuth();
        UUID reporterId        = extractUserId(auth);
        String reporterRole    = extractRole(auth);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ticketService.createTicket(req, reporterId, reporterRole));
    }


    // List tickets


    @GetMapping
    public ResponseEntity<Page<TicketResponse>> listTickets(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID assignedTo,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {

        Authentication auth = getAuth();
        UUID callerId       = extractUserId(auth);
        String callerRole   = extractRole(auth);

        Page<TicketResponse> page = ticketService.listTickets(
                callerId, callerRole, status, priority, categoryId, assignedTo, pageable);
        return ResponseEntity.ok(page);
    }


    // Get ticket detail


    @GetMapping("/{id}")
    public ResponseEntity<TicketDetailResponse> getTicket(@PathVariable UUID id) {
        Authentication auth = getAuth();
        UUID callerId       = extractUserId(auth);
        String callerRole   = extractRole(auth);
        return ResponseEntity.ok(ticketService.getTicketDetail(id, callerId, callerRole));
    }


    // Update status (with optimistic locking)


    @PatchMapping("/{id}/status")
    @RequiresPermission("TICKET_UPDATE_STATUS")
    public ResponseEntity<TicketResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTicketStatusRequest req) {

        Authentication auth = getAuth();
        UUID callerId       = extractUserId(auth);
        String callerRole   = extractRole(auth);

        return ResponseEntity.ok(ticketService.updateStatus(id, req, callerId, callerRole));
    }


    // Comments


    @PostMapping("/{id}/comments")
    @RequiresPermission("TICKET_COMMENT")
    public ResponseEntity<CommentResponse> addComment(
            @PathVariable UUID id,
            @Valid @RequestBody CreateCommentRequest req) {

        Authentication auth = getAuth();
        UUID authorId       = extractUserId(auth);
        String authorRole   = extractRole(auth);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ticketService.addComment(id, req, authorId, authorRole));
    }


    // Assignment explanation


    @GetMapping("/{id}/assignment-explanation")
    @RequiresPermission("TICKET_VIEW_ALL")
    public ResponseEntity<List<AssignmentLogResponse>> assignmentExplanation(
            @PathVariable UUID id) {
        return ResponseEntity.ok(ticketService.getAssignmentExplanation(id));
    }


    // Helpers


    private Authentication getAuth() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private UUID extractUserId(Authentication auth) {
        Object principal = auth.getPrincipal();
        String userIdStr = (principal instanceof org.springframework.security.core.userdetails.UserDetails user)
                ? user.getUsername()
                : principal.toString();
        return UUID.fromString(userIdStr);
    }

    /**
     * Extracts the bare role name from the authentication object.
     * {@link com.techdesk.common.security.JwtAuthenticationFilter} stores authorities as
     * {@code "ROLE_IT_STAFF"}, so we strip the {@code "ROLE_"} prefix.
     */
    private String extractRole(Authentication auth) {
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring(5))
                .findFirst()
                .orElse("UNKNOWN");
    }
}
