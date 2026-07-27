package com.techdesk.ticket.ticket.service;

import com.techdesk.common.audit.AuditEventPublisher;
import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.ticket.assignment.service.AssignmentOutcome;
import com.techdesk.ticket.assignment.service.AutoAssignmentEngine;
import com.techdesk.ticket.category.entity.TicketCategory;
import com.techdesk.ticket.category.dto.response.PriorityPreviewResponse;
import com.techdesk.ticket.category.repository.TicketCategoryRepository;
import com.techdesk.ticket.category.service.PriorityEngine;
import com.techdesk.ticket.ticket.client.NotificationClient;
import com.techdesk.ticket.ticket.client.SlaClient;
import com.techdesk.ticket.ticket.dto.request.CreateTicketRequest;
import com.techdesk.ticket.ticket.dto.request.UpdateTicketStatusRequest;
import com.techdesk.ticket.ticket.dto.response.TicketResponse;
import com.techdesk.ticket.ticket.entity.Ticket;
import com.techdesk.ticket.ticket.repository.TicketAssignmentLogRepository;
import com.techdesk.ticket.ticket.repository.TicketCommentRepository;
import com.techdesk.ticket.ticket.repository.TicketRepository;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Chaos / resilience tests — validates that the notification fire-wall contract is upheld.
 *
 * <p>The contract: {@link TicketService#notifySafe} is designed as a <em>best-effort</em>
 * notification channel. A downstream outage in {@code notification-service} (or any transient
 * Feign / network failure) must NEVER propagate an exception to the caller and must NEVER
 * roll back a successful ticket operation. These tests simulate an {@code notification-service}
 * outage by configuring {@link NotificationClient} to throw {@link FeignException} on every
 * invocation and then asserting that:
 * <ol>
 *   <li>the core operation (create / status-change) still returns a valid result,</li>
 *   <li>no exception escapes the service boundary, and</li>
 *   <li>the ticket is persisted regardless of the notification failure.</li>
 * </ol>
 *
 * <p>This is the canonical approach for proving a fire-wall contract in a
 * synchronous Feign-based microservice topology without RabbitMQ.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationResilience — notification-service outage must not break ticket operations")
class NotificationResilienceTest {

    @Mock TicketRepository ticketRepository;
    @Mock TicketCommentRepository commentRepository;
    @Mock TicketAssignmentLogRepository logRepository;
    @Mock TicketCategoryRepository categoryRepository;
    @Mock PriorityEngine priorityEngine;
    @Mock AutoAssignmentEngine autoAssignmentEngine;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock NotificationClient notificationClient;
    @Mock SlaClient slaClient;
    @Mock AuditEventPublisher auditEventPublisher;

    @InjectMocks TicketService ticketService;

    private final UUID reporterId  = UUID.randomUUID();
    private final UUID staffId     = UUID.randomUUID();
    private final UUID categoryId  = UUID.randomUUID();
    private final UUID ticketId    = UUID.randomUUID();

    /** Returns a {@link FeignException} that simulates a 503 from notification-service. */
    private FeignException simulatedOutage() {
        Request request = Request.create(
                Request.HttpMethod.POST,
                "http://notification-service/internal/notification-events",
                Collections.emptyMap(),
                null,
                StandardCharsets.UTF_8,
                new RequestTemplate()
        );
        return FeignException.errorStatus("send",
                feign.Response.builder()
                        .status(503)
                        .reason("Service Unavailable")
                        .request(request)
                        .headers(Collections.emptyMap())
                        .build());
    }

    private TicketCategory category() {
        return new TicketCategory(categoryId, "Network", "Networking issues");
    }

    private Ticket savedTicket(String status) {
        return new Ticket(ticketId, "VPN not working", "Cannot connect", status, "MEDIUM",
                category(), reporterId);
    }

    private PriorityPreviewResponse mediumPreview() {
        return new PriorityPreviewResponse(
                "MEDIUM",
                Map.of("CRITICAL", 0, "HIGH", 0, "MEDIUM", 0, "LOW", 0),
                false, List.of(), "No rules matched");
    }

    @BeforeEach
    void notificationServiceIsDown() {
        // Simulate notification-service being completely unavailable.
        // Every call to NotificationClient.send() will throw FeignException (503).
        // lenient() is needed because some tests (like non-notifying transitions) won't trigger it.
        lenient().doThrow(simulatedOutage())
                .when(notificationClient)
                .send(any(NotificationEventRequest.class));
    }

    @Nested
    @DisplayName("createTicket — notification outage")
    class CreateTicketWithOutage {

        @Test
        @DisplayName("ticket is persisted and a valid response is returned even when notification-service is down")
        void ticketCreationSucceedsWhenNotificationServiceIsDown() {
            // Arrange
            Ticket persistedTicket = savedTicket("OPEN");
            when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category()));
            when(priorityEngine.evaluate(any(), any(), any(), any())).thenReturn(mediumPreview());
            when(ticketRepository.save(any())).thenReturn(persistedTicket);
            // Auto-assignment engine finds no staff → ticket stays OPEN (no second notify call)
            when(autoAssignmentEngine.assign(any(), any(), any()))
                    .thenReturn(new AssignmentOutcome(null, "{\"reason\":\"no-eligible-staff\"}"));

            CreateTicketRequest req = new CreateTicketRequest(
                    "VPN not working", "Cannot connect to corporate VPN", categoryId, "Engineering");

            // Act — must not throw despite notification-service being down
            assertThatCode(() -> {
                TicketResponse response = ticketService.createTicket(req, reporterId, "EMPLOYEE");
                // Assert — ticket was created and a meaningful response is returned
                assertThat(response).isNotNull();
                assertThat(response.id()).isEqualTo(ticketId);
                assertThat(response.status()).isEqualTo("OPEN");
            }).doesNotThrowAnyException();

            // Assert — notification was attempted (proving notifySafe was called)
            verify(notificationClient, atLeastOnce()).send(any(NotificationEventRequest.class));
            // Assert — the ticket WAS persisted regardless of the notification failure
            verify(ticketRepository, atLeastOnce()).save(any(Ticket.class));
        }

        @Test
        @DisplayName("auto-assignment notification failure does not prevent assignment persisting")
        void autoAssignmentNotificationFailureDoesNotRollBackAssignment() {
            // Arrange
            Ticket openTicket    = savedTicket("OPEN");
            Ticket assignedTicket = savedTicket("AUTO_ASSIGNED");
            assignedTicket.assignTo(staffId);

            when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category()));
            when(priorityEngine.evaluate(any(), any(), any(), any())).thenReturn(mediumPreview());
            // First save (create) returns OPEN, second save (assign) returns AUTO_ASSIGNED
            when(ticketRepository.save(any()))
                    .thenReturn(openTicket)
                    .thenReturn(assignedTicket);
            // Engine assigns to a staff member — this triggers a second notifySafe call
            when(autoAssignmentEngine.assign(any(), any(), any()))
                    .thenReturn(new AssignmentOutcome(staffId, "{\"reason\":\"skill-match\"}"));
            when(logRepository.save(any())).thenAnswer(i -> i.getArgument(0));

            CreateTicketRequest req = new CreateTicketRequest(
                    "VPN not working", "Cannot connect to corporate VPN", categoryId, "Engineering");

            // Act — must not throw; two notifications fire, both fail, neither breaks the flow
            assertThatCode(() -> {
                TicketResponse response = ticketService.createTicket(req, reporterId, "EMPLOYEE");
                assertThat(response).isNotNull();
                // The final state is AUTO_ASSIGNED (the second save return value)
                assertThat(response.status()).isEqualTo("AUTO_ASSIGNED");
            }).doesNotThrowAnyException();

            // Both the TICKET_CREATED notification and the TICKET_ASSIGNED notification were attempted
            verify(notificationClient, times(2)).send(any(NotificationEventRequest.class));
            // Assignment was persisted despite both notification failures
            verify(ticketRepository, times(2)).save(any(Ticket.class));
        }
    }

    @Nested
    @DisplayName("updateTicketStatus — notification outage")
    class StatusUpdateWithOutage {

        @Test
        @DisplayName("RESOLVED status change succeeds and persists even when notification-service is down")
        void resolutionNotificationFailureDoesNotRollBackStatusChange() {
            // Arrange
            Ticket inProgressTicket = savedTicket("IN_PROGRESS");
            Ticket resolvedTicket   = savedTicket("RESOLVED");

            when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(inProgressTicket));
            when(ticketRepository.save(any())).thenReturn(resolvedTicket);

            UpdateTicketStatusRequest req = new UpdateTicketStatusRequest("RESOLVED", 0L);

            // Act — notification fires for RESOLVED transition but notification-service is down
            assertThatCode(() -> {
                TicketResponse response = ticketService.updateStatus(
                        ticketId, req, staffId, "IT_STAFF");
                assertThat(response).isNotNull();
                assertThat(response.status()).isEqualTo("RESOLVED");
            }).doesNotThrowAnyException();

            // Assert — reporter was notified (attempted), failure was swallowed
            verify(notificationClient, atLeastOnce()).send(any(NotificationEventRequest.class));
            // Assert — status change was persisted
            verify(ticketRepository).save(any(Ticket.class));
        }

        @Test
        @DisplayName("non-notifying status transitions still complete when notification-service is down")
        void nonNotifyingTransitionSucceedsEvenWithBrokenNotificationClient() {
            // Arrange: IN_PROGRESS → CLOSED does NOT trigger a notifySafe call in TicketService,
            // but we still verify the status machine and persistence work end-to-end
            // even when the client is wired to throw.
            Ticket inProgressTicket = savedTicket("IN_PROGRESS");
            Ticket escalatedTicket  = savedTicket("ESCALATED");

            when(ticketRepository.findById(ticketId)).thenReturn(Optional.of(inProgressTicket));
            when(ticketRepository.save(any())).thenReturn(escalatedTicket);

            UpdateTicketStatusRequest req = new UpdateTicketStatusRequest("ESCALATED", 0L);

            assertThatCode(() -> {
                TicketResponse response = ticketService.updateStatus(
                        ticketId, req, staffId, "IT_STAFF");
                assertThat(response.status()).isEqualTo("ESCALATED");
            }).doesNotThrowAnyException();

            // For this transition no notification is triggered
            verify(notificationClient, never()).send(any(NotificationEventRequest.class));
            verify(ticketRepository).save(any(Ticket.class));
        }
    }
}
