package com.techdesk.ticket.ticket.service;

import com.techdesk.ticket.assignment.service.AssignmentOutcome;
import com.techdesk.ticket.assignment.service.AutoAssignmentEngine;
import com.techdesk.ticket.category.entity.TicketCategory;
import com.techdesk.ticket.category.repository.TicketCategoryRepository;
import com.techdesk.ticket.category.service.PriorityEngine;
import com.techdesk.ticket.ticket.dto.request.CreateCommentRequest;
import com.techdesk.ticket.ticket.dto.request.CreateTicketRequest;
import com.techdesk.ticket.ticket.dto.request.UpdateTicketStatusRequest;
import com.techdesk.ticket.ticket.dto.response.CommentResponse;
import com.techdesk.ticket.ticket.dto.response.TicketDetailResponse;
import com.techdesk.ticket.ticket.dto.response.TicketResponse;
import com.techdesk.ticket.ticket.entity.Ticket;
import com.techdesk.ticket.ticket.entity.TicketComment;
import com.techdesk.ticket.ticket.exception.InternalCommentForbiddenException;
import com.techdesk.ticket.ticket.exception.InvalidStatusTransitionException;
import com.techdesk.ticket.ticket.exception.TicketNotFoundException;
import com.techdesk.ticket.ticket.repository.TicketAssignmentLogRepository;
import com.techdesk.ticket.ticket.repository.TicketCommentRepository;
import com.techdesk.ticket.ticket.repository.TicketRepository;
import com.techdesk.ticket.category.dto.response.PriorityPreviewResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock TicketRepository ticketRepository;
    @Mock TicketCommentRepository commentRepository;
    @Mock TicketAssignmentLogRepository logRepository;
    @Mock TicketCategoryRepository categoryRepository;
    @Mock PriorityEngine priorityEngine;
    @Mock AutoAssignmentEngine autoAssignmentEngine;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock com.techdesk.ticket.ticket.client.NotificationClient notificationClient;
    @Mock com.techdesk.ticket.ticket.client.SlaClient slaClient;
    @Mock com.techdesk.common.audit.AuditEventPublisher auditEventPublisher;

    // TicketService uses constructor injection
    @InjectMocks TicketService ticketService;

    private final UUID reporterId  = UUID.randomUUID();
    private final UUID categoryId  = UUID.randomUUID();
    private final UUID ticketId    = UUID.randomUUID();

    private TicketCategory mockCategory() {
        return new TicketCategory(categoryId, "Network", "Networking issues");
    }

    private Ticket mockTicket(String status) {
        return new Ticket(ticketId, "VPN not working", "Cannot connect", status, "HIGH",
                mockCategory(), reporterId);
    }

    private PriorityPreviewResponse mediumPreview() {
        return new PriorityPreviewResponse(
                "MEDIUM",
                Map.of("CRITICAL", 0, "HIGH", 0, "MEDIUM", 0, "LOW", 0),
                false, List.of(), "No rules configured");
    }

    private PriorityPreviewResponse highPreview() {
        return new PriorityPreviewResponse(
                "HIGH",
                Map.of("CRITICAL", 0, "HIGH", 20, "MEDIUM", 0, "LOW", 0),
                false, List.of(UUID.randomUUID()), null);
    }

    // Scenario 1: createTicket calls priority engine
    @Test
    @DisplayName("createTicket — priority engine is called and priority is applied")
    void createTicket_callsEngine_usesPriority() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(mockCategory()));
        when(priorityEngine.evaluate(any(), any(), any(), any())).thenReturn(highPreview());
        when(autoAssignmentEngine.assign(any(), any(), any())).thenReturn(new AssignmentOutcome(null, "{}"));
        when(ticketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(logRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new CreateTicketRequest("VPN issue", "Cannot connect to VPN", categoryId, "Engineering");
        TicketResponse result = ticketService.createTicket(req, reporterId, "EMPLOYEE");

        assertThat(result.priority()).isEqualTo("HIGH");
        verify(priorityEngine, times(1)).evaluate(categoryId, "VPN issue", "Cannot connect to VPN", "Engineering");
    }

    // Scenario 2: createTicket publishes TicketStatusChangedEvent
    @Test
    @DisplayName("createTicket — publishes TicketStatusChangedEvent with OPEN status")
    void createTicket_publishesEvent() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(mockCategory()));
        when(priorityEngine.evaluate(any(), any(), any(), any())).thenReturn(mediumPreview());
        when(autoAssignmentEngine.assign(any(), any(), any())).thenReturn(new AssignmentOutcome(null, "{}"));
        when(ticketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(logRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new CreateTicketRequest("Printer broken", "Printer not working", categoryId, null);
        ticketService.createTicket(req, reporterId, "EMPLOYEE");

        verify(eventPublisher, times(1)).publishEvent(any());
    }

    // Scenario 3: createTicket writes assignment log entry
    @Test
    @DisplayName("createTicket — writes CREATED entry to assignment log")
    void createTicket_writesAssignmentLog() {
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(mockCategory()));
        when(priorityEngine.evaluate(any(), any(), any(), any())).thenReturn(mediumPreview());
        when(autoAssignmentEngine.assign(any(), any(), any())).thenReturn(new AssignmentOutcome(null, "{}"));
        when(ticketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(logRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new CreateTicketRequest("Screen flickering", "Display issue", categoryId, "HR");
        ticketService.createTicket(req, reporterId, "EMPLOYEE");

        // logRepository.save must have been called once (CREATED action)
        verify(logRepository, times(1)).save(argThat(log -> "CREATED".equals(log.getAction())));
    }

    // Scenario 4: updateStatus valid transition
    @Test
    @DisplayName("updateStatus — valid transition updates status and publishes event")
    void updateStatus_valid_updatesAndPublishes() {
        var ticket = mockTicket("AUTO_ASSIGNED");
        when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(logRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new UpdateTicketStatusRequest("IN_PROGRESS", 0L);
        TicketResponse result = ticketService.updateStatus(ticketId, req, reporterId, "IT_STAFF");

        assertThat(result.status()).isEqualTo("IN_PROGRESS");
        verify(eventPublisher, times(1)).publishEvent(any());
    }

    // Scenario 5: updateStatus invalid transition throws
    @Test
    @DisplayName("updateStatus — invalid transition throws InvalidStatusTransitionException")
    void updateStatus_invalidTransition_throws() {
        var ticket = mockTicket("OPEN");
        when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));

        var req = new UpdateTicketStatusRequest("RESOLVED", 0L);
        assertThatThrownBy(() ->
                ticketService.updateStatus(ticketId, req, reporterId, "IT_STAFF"))
                .isInstanceOf(InvalidStatusTransitionException.class);

        verify(ticketRepository, never()).save(any());
    }

    // Scenario 6: addComment internal as EMPLOYEE 403
    @Test
    @DisplayName("addComment — EMPLOYEE posting internal note throws InternalCommentForbiddenException")
    void addComment_internalAsEmployee_forbidden() {
        var req = new CreateCommentRequest("internal note", true);

        assertThatThrownBy(() ->
                ticketService.addComment(ticketId, req, reporterId, "EMPLOYEE"))
                .isInstanceOf(InternalCommentForbiddenException.class);

        verify(commentRepository, never()).save(any());
    }

    // Scenario 7: addComment public as EMPLOYEE saved
    @Test
    @DisplayName("addComment — EMPLOYEE posting public comment is saved successfully")
    void addComment_publicAsEmployee_saved() {
        var ticket = mockTicket("IN_PROGRESS");
        when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
        when(commentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(logRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new CreateCommentRequest("I brought the laptop", false);
        CommentResponse result = ticketService.addComment(ticketId, req, reporterId, "EMPLOYEE");

        assertThat(result.isInternal()).isFalse();
        assertThat(result.commentText()).isEqualTo("I brought the laptop");
        verify(commentRepository, times(1)).save(any());
    }

    // Scenario 8: getTicketDetail filters internal comments for EMPLOYEE
    @Test
    @DisplayName("getTicketDetail — EMPLOYEE sees only public comments, not internal ones")
    void getTicketDetail_employee_filtersInternalComments() {
        var ticket = mockTicket("IN_PROGRESS");
        when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
        when(logRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)).thenReturn(List.of());

        // Two comments: one public, one internal
        var publicComment   = new TicketComment(UUID.randomUUID(), ticket, UUID.randomUUID(),
                "Public note", false);
        var internalComment = new TicketComment(UUID.randomUUID(), ticket, UUID.randomUUID(),
                "Internal note", true);

        when(commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId))
                .thenReturn(List.of(publicComment, internalComment));

        // Caller is the reporter — allowed to view their own ticket.
        TicketDetailResponse detail = ticketService.getTicketDetail(ticketId, reporterId, "EMPLOYEE");

        assertThat(detail.comments()).hasSize(1);
        assertThat(detail.comments().get(0).commentText()).isEqualTo("Public note");
        assertThat(detail.comments().get(0).isInternal()).isFalse();
    }

    // SECURITY (Phase 6.4 review): ticket GET-by-id must enforce object-level authorization.
    @Test
    @DisplayName("SECURITY: EMPLOYEE cannot read another employee's ticket (IDOR)")
    void getTicketDetail_employeeReadingOthersTicket_throwsNotFound() {
        var ticket = mockTicket("IN_PROGRESS"); // reporterId owns it
        when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));

        UUID attacker = UUID.randomUUID(); // a different employee
        assertThatThrownBy(() -> ticketService.getTicketDetail(ticketId, attacker, "EMPLOYEE"))
                .isInstanceOf(TicketNotFoundException.class);
    }

    @Test
    @DisplayName("SECURITY: IT_STAFF cannot read a ticket not assigned to them (IDOR)")
    void getTicketDetail_staffReadingUnassignedTicket_throwsNotFound() {
        var ticket = mockTicket("IN_PROGRESS"); // assignedTo is null / not this staffer
        when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));

        UUID otherStaff = UUID.randomUUID();
        assertThatThrownBy(() -> ticketService.getTicketDetail(ticketId, otherStaff, "IT_STAFF"))
                .isInstanceOf(TicketNotFoundException.class);
    }

    @Test
    @DisplayName("IT_MANAGER may read any ticket in the tenant")
    void getTicketDetail_manager_allowed() {
        var ticket = mockTicket("IN_PROGRESS");
        when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
        when(commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)).thenReturn(List.of());
        when(logRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)).thenReturn(List.of());

        TicketDetailResponse detail = ticketService.getTicketDetail(ticketId, UUID.randomUUID(), "IT_MANAGER");
        assertThat(detail).isNotNull();
    }
}
