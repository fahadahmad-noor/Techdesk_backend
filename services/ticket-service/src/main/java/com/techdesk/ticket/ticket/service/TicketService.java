package com.techdesk.ticket.ticket.service;

import com.techdesk.ticket.category.exception.CategoryNotFoundException;
import com.techdesk.ticket.category.repository.TicketCategoryRepository;
import com.techdesk.ticket.category.service.PriorityEngine;
import com.techdesk.ticket.ticket.dto.request.CreateCommentRequest;
import com.techdesk.ticket.ticket.dto.request.CreateTicketRequest;
import com.techdesk.ticket.ticket.dto.request.UpdateTicketStatusRequest;
import com.techdesk.ticket.ticket.dto.response.AssignmentLogResponse;
import com.techdesk.ticket.ticket.dto.response.CommentResponse;
import com.techdesk.ticket.ticket.dto.response.TicketDetailResponse;
import com.techdesk.ticket.ticket.dto.response.TicketResponse;
import com.techdesk.ticket.ticket.entity.Ticket;
import com.techdesk.ticket.ticket.entity.TicketAssignmentLog;
import com.techdesk.ticket.ticket.entity.TicketComment;
import com.techdesk.ticket.ticket.event.TicketStatusChangedEvent;
import com.techdesk.ticket.ticket.exception.InternalCommentForbiddenException;
import com.techdesk.ticket.ticket.exception.TicketNotFoundException;
import com.techdesk.ticket.ticket.repository.TicketAssignmentLogRepository;
import com.techdesk.ticket.ticket.repository.TicketCommentRepository;
import com.techdesk.ticket.ticket.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

// Orchestrates ticket creation, status transitions, comments, and history queries.
// Determines priority at creation and hides internal notes from employees.
@Service
@Transactional
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    // Restricts employees from posting internal notes or seeing internal comments.
    private static final String ROLE_EMPLOYEE = "EMPLOYEE";

    private final TicketRepository ticketRepository;
    private final TicketCommentRepository commentRepository;
    private final TicketAssignmentLogRepository logRepository;
    private final TicketCategoryRepository categoryRepository;
    private final PriorityEngine priorityEngine;
    private final ApplicationEventPublisher eventPublisher;
    private final TicketStatusMachine statusMachine;

    public TicketService(TicketRepository ticketRepository,
                         TicketCommentRepository commentRepository,
                         TicketAssignmentLogRepository logRepository,
                         TicketCategoryRepository categoryRepository,
                         PriorityEngine priorityEngine,
                         ApplicationEventPublisher eventPublisher) {
        this.ticketRepository  = ticketRepository;
        this.commentRepository = commentRepository;
        this.logRepository     = logRepository;
        this.categoryRepository = categoryRepository;
        this.priorityEngine    = priorityEngine;
        this.eventPublisher    = eventPublisher;
        this.statusMachine     = new TicketStatusMachine(); // stateless
    }

    // Creates a new ticket.
    public TicketResponse createTicket(CreateTicketRequest req, UUID reporterId, String reporterRole) {
        var category = categoryRepository.findById(req.categoryId())
                .orElseThrow(() -> new CategoryNotFoundException(req.categoryId()));

        // Priority engine is read-only
        var preview  = priorityEngine.evaluate(req.categoryId(), req.description(), req.reporterDept());
        String priority = preview.predictedPriority();

        var ticket = new Ticket(
                UUID.randomUUID(),
                req.title(),
                req.description(),
                "OPEN",
                priority,
                category,
                reporterId
        );
        var saved = ticketRepository.save(ticket);

        // Audit log
        writeLog(saved, null, reporterId, "CREATED",
                String.format("{\"priority\":\"%s\",\"source\":\"engine\"}", priority));

        // Event (no previous status on creation)
        eventPublisher.publishEvent(
                new TicketStatusChangedEvent(this, saved.getId(), null, "OPEN", reporterId, reporterRole));

        log.info("Ticket created id={} priority={} reporter={}", saved.getId(), priority, reporterId);
        return TicketResponse.from(saved);
    }

    // Lists tickets with optional filters.
    @Transactional(readOnly = true)
    public Page<TicketResponse> listTickets(UUID callerId, String callerRole,
                                            String status, String priority,
                                            UUID categoryId, UUID assignedTo,
                                            Pageable pageable) {
        if (ROLE_EMPLOYEE.equals(callerRole)) {
            return ticketRepository
                    .findByReporter(callerId, status, priority, pageable)
                    .map(TicketResponse::from);
        }
        return ticketRepository
                .findAllFiltered(status, priority, categoryId, assignedTo, pageable)
                .map(TicketResponse::from);
    }

    // Returns full ticket detail with comments and assignment history.
    @Transactional(readOnly = true)
    public TicketDetailResponse getTicketDetail(UUID ticketId, String callerRole) {
        var ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new TicketNotFoundException(ticketId));

        List<TicketComment> rawComments = commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId);

        // Filter internal notes for employees
        List<CommentResponse> comments = rawComments.stream()
                .filter(c -> !ROLE_EMPLOYEE.equals(callerRole) || !c.isInternal())
                .map(CommentResponse::from)
                .toList();

        List<AssignmentLogResponse> history = logRepository
                .findByTicketIdOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(AssignmentLogResponse::from)
                .toList();

        return TicketDetailResponse.from(ticket, comments, history);
    }

    // Updates the ticket status while enforcing state machine rules and optimistic locking.
    public TicketResponse updateStatus(UUID ticketId, UpdateTicketStatusRequest req,
                                       UUID callerId, String callerRole) {
        var ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new TicketNotFoundException(ticketId));

        String previousStatus = ticket.getStatus();

        // Validate the transition before touching the entity
        statusMachine.validate(previousStatus, req.newStatus(), callerRole);

        ticket.updateStatus(req.newStatus());

        // Save triggers optimistic locking check to ensure no concurrent modifications occurred
        var saved = ticketRepository.save(ticket);

        // Audit log
        writeLog(saved, null, callerId, "STATUS_CHANGED",
                String.format("{\"from\":\"%s\",\"to\":\"%s\"}", previousStatus, req.newStatus()));

        // Event
        eventPublisher.publishEvent(
                new TicketStatusChangedEvent(this, saved.getId(), previousStatus,
                        req.newStatus(), callerId, callerRole));

        log.info("Ticket {} status changed {} → {} by {}", ticketId, previousStatus, req.newStatus(), callerId);
        return TicketResponse.from(saved);
    }

    // Adds a comment to a ticket.
    public CommentResponse addComment(UUID ticketId, CreateCommentRequest req,
                                      UUID authorId, String authorRole) {
        if (req.isInternal() && ROLE_EMPLOYEE.equals(authorRole)) {
            throw new InternalCommentForbiddenException();
        }

        var ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new TicketNotFoundException(ticketId));

        var comment = new TicketComment(
                UUID.randomUUID(),
                ticket,
                authorId,
                req.commentText(),
                req.isInternal()
        );
        var saved = commentRepository.save(comment);

        // Audit log
        writeLog(ticket, null, authorId, "COMMENT_ADDED",
                String.format("{\"isInternal\":%s}", req.isInternal()));

        log.info("Comment added to ticket={} by={} internal={}", ticketId, authorId, req.isInternal());
        return CommentResponse.from(saved);
    }

    // Returns the full lifecycle log for a ticket to explain assignment and priority changes.
    @Transactional(readOnly = true)
    public List<AssignmentLogResponse> getAssignmentExplanation(UUID ticketId) {
        if (!ticketRepository.existsById(ticketId)) {
            throw new TicketNotFoundException(ticketId);
        }
        return logRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(AssignmentLogResponse::from)
                .toList();
    }

    private void writeLog(Ticket ticket, UUID assignedTo, UUID actorId,
                          String action, String reasonJson) {
        var entry = new TicketAssignmentLog(
                UUID.randomUUID(), ticket, assignedTo, actorId, action, reasonJson);
        logRepository.save(entry);
    }
}
