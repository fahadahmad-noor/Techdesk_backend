package com.techdesk.ticket.ticket.service;

import com.techdesk.ticket.assignment.service.AssignmentOutcome;
import com.techdesk.ticket.assignment.service.AutoAssignmentEngine;
import com.techdesk.ticket.category.exception.CategoryNotFoundException;
import com.techdesk.ticket.category.repository.TicketCategoryRepository;
import com.techdesk.ticket.category.service.PriorityEngine;
import com.techdesk.ticket.ticket.client.NotificationClient;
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
import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.notification.NotificationType;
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

    // Actor recorded when the auto-assignment engine (not a human) moves a ticket's status.
    private static final String ROLE_SYSTEM = "SYSTEM";

    private final TicketRepository ticketRepository;
    private final TicketCommentRepository commentRepository;
    private final TicketAssignmentLogRepository logRepository;
    private final TicketCategoryRepository categoryRepository;
    private final PriorityEngine priorityEngine;
    private final AutoAssignmentEngine autoAssignmentEngine;
    private final ApplicationEventPublisher eventPublisher;
    private final TicketStatusMachine statusMachine;
    private final NotificationClient notificationClient;

    public TicketService(TicketRepository ticketRepository,
                         TicketCommentRepository commentRepository,
                         TicketAssignmentLogRepository logRepository,
                         TicketCategoryRepository categoryRepository,
                         PriorityEngine priorityEngine,
                         AutoAssignmentEngine autoAssignmentEngine,
                         ApplicationEventPublisher eventPublisher,
                         NotificationClient notificationClient) {
        this.ticketRepository  = ticketRepository;
        this.commentRepository = commentRepository;
        this.logRepository     = logRepository;
        this.categoryRepository = categoryRepository;
        this.priorityEngine    = priorityEngine;
        this.autoAssignmentEngine = autoAssignmentEngine;
        this.eventPublisher    = eventPublisher;
        this.statusMachine     = new TicketStatusMachine(); // stateless
        this.notificationClient = notificationClient;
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

        notifySafe(reporterId, NotificationType.TICKET_CREATED,
                "Ticket created: " + req.title(),
                "Your ticket has been submitted with priority " + priority + ".");

        saved = autoAssign(saved, reporterId, priority);

        return TicketResponse.from(saved);
    }

    // Runs the auto-assignment engine right after creation and, if a staff member was
    // selected, transitions OPEN → AUTO_ASSIGNED as the SYSTEM actor. Leaves the ticket
    // OPEN (for manual assignment) if no eligible IT_STAFF exists yet. Passing the
    // priority engine's output through lets the assignment engine's priorityExperience
    // factor reward staff with a track record at this same priority level.
    private Ticket autoAssign(Ticket ticket, UUID reporterId, String priority) {
        AssignmentOutcome outcome = autoAssignmentEngine.assign(ticket.getCategory(), reporterId, priority);

        if (!outcome.isAssigned()) {
            log.info("Ticket {} left OPEN — no eligible IT_STAFF for auto-assignment", ticket.getId());
            return ticket;
        }

        statusMachine.validate(ticket.getStatus(), "AUTO_ASSIGNED", ROLE_SYSTEM);
        ticket.assignTo(outcome.assignedStaffId());
        ticket.updateStatus("AUTO_ASSIGNED");
        var saved = ticketRepository.save(ticket);

        writeLog(saved, outcome.assignedStaffId(), null, "ASSIGNED", outcome.reasonJson());

        eventPublisher.publishEvent(
                new TicketStatusChangedEvent(this, saved.getId(), "OPEN", "AUTO_ASSIGNED", null, ROLE_SYSTEM));

        notifySafe(outcome.assignedStaffId(), NotificationType.TICKET_ASSIGNED,
                "New ticket assigned to you",
                "Ticket '" + ticket.getTitle() + "' has been assigned to you.");

        log.info("Ticket {} auto-assigned to staffId={}", saved.getId(), outcome.assignedStaffId());
        return saved;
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

        // Notify reporter when ticket is resolved
        if ("RESOLVED".equals(req.newStatus())) {
            notifySafe(saved.getReporterId(), NotificationType.TICKET_RESOLVED,
                    "Your ticket has been resolved",
                    "Ticket '" + saved.getTitle() + "' has been marked as resolved.");
        }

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

        // Notify the other party (non-internal comments only)
        if (!req.isInternal()) {
            UUID recipientId = ROLE_EMPLOYEE.equals(authorRole)
                    ? ticket.getAssignedTo()   // employee commented → notify assigned staff
                    : ticket.getReporterId();   // staff commented → notify reporter
            if (recipientId != null) {
                notifySafe(recipientId, NotificationType.COMMENT_ADDED,
                        "New comment on ticket: " + ticket.getTitle(),
                        "A new comment has been added to your ticket.");
            }
        }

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

    // Best-effort notification — a downstream outage must never break core ticket operations.
    private void notifySafe(UUID recipientId, NotificationType type, String title, String message) {
        if (recipientId == null) return;
        try {
            notificationClient.send(new NotificationEventRequest(recipientId, null, type, title, message));
        } catch (Exception ex) {
            log.warn("Failed to send notification type={} title={}: {}", type, title, ex.getMessage());
        }
    }
}
