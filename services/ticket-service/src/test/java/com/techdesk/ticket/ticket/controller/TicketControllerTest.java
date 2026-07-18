package com.techdesk.ticket.ticket.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.ticket.ticket.dto.response.AssignmentLogResponse;
import com.techdesk.ticket.ticket.dto.response.CommentResponse;
import com.techdesk.ticket.ticket.dto.response.TicketDetailResponse;
import com.techdesk.ticket.ticket.dto.response.TicketResponse;
import com.techdesk.ticket.ticket.exception.InvalidStatusTransitionException;
import com.techdesk.ticket.ticket.exception.TicketNotFoundException;
import com.techdesk.ticket.ticket.entity.Ticket;
import com.techdesk.ticket.ticket.service.TicketService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** {@code @WebMvcTest} slice for {@link TicketController}. */
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import com.techdesk.ticket.config.SecurityConfig;
import com.techdesk.ticket.ticket.exception.TicketExceptionHandler;

@WebMvcTest(
        controllers = TicketController.class,
        excludeAutoConfiguration = SecurityAutoConfiguration.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {SecurityConfig.class, com.techdesk.common.security.JwtAuthenticationFilter.class}
        )
)
@Import(TicketExceptionHandler.class)
class TicketControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean TicketService ticketService;

    private final UUID ticketId = UUID.randomUUID();

    private TicketResponse sampleTicket() {
        return new TicketResponse(
                ticketId, "VPN issue", "OPEN", "HIGH",
                UUID.randomUUID(), "Network",
                UUID.randomUUID(), null, 0,
                LocalDateTime.now(), LocalDateTime.now()
        );
    }

    // Scenario 1: POST /api/tickets valid 201
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"IT_STAFF"})
    @DisplayName("POST /api/tickets valid body → 201 Created")
    void createTicket_valid_201() throws Exception {
        when(ticketService.createTicket(any(), any(), any())).thenReturn(sampleTicket());

        mockMvc.perform(post("/api/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"VPN issue\",\"description\":\"Cannot connect\"," +
                                 "\"categoryId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("VPN issue"))
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    // Scenario 2: POST /api/tickets blank title 400
    @Test
    @WithMockUser(roles = {"EMPLOYEE"})
    @DisplayName("POST /api/tickets blank title → 400 Bad Request")
    void createTicket_blankTitle_400() throws Exception {
        mockMvc.perform(post("/api/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"description\":\"desc\"," +
                                 "\"categoryId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isBadRequest());
    }

    // Scenario 3: GET /api/tickets with filters 200
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"IT_MANAGER"})
    @DisplayName("GET /api/tickets with status filter → 200 paginated")
    void listTickets_withFilters_200() throws Exception {
        when(ticketService.listTickets(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(sampleTicket())));

        mockMvc.perform(get("/api/tickets?status=OPEN&page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("VPN issue"));
    }

    // Scenario 4: GET /api/tickets/{id} found 200
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"IT_STAFF"})
    @DisplayName("GET /api/tickets/{id} found → 200 with detail")
    void getTicket_found_200() throws Exception {
        var detail = new TicketDetailResponse(
                ticketId, "VPN issue", "Cannot connect", "OPEN", "HIGH",
                UUID.randomUUID(), "Network", UUID.randomUUID(), null,
                false, null, 0, LocalDateTime.now(), LocalDateTime.now(),
                List.of(), List.of()
        );
        when(ticketService.getTicketDetail(any(), any(), any())).thenReturn(detail);

        mockMvc.perform(get("/api/tickets/" + ticketId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ticketId.toString()))
                .andExpect(jsonPath("$.title").value("VPN issue"));
    }

    // Scenario 5: GET /api/tickets/{id} missing 404
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"IT_STAFF"})
    @DisplayName("GET /api/tickets/{id} missing → 404 Not Found")
    void getTicket_notFound_404() throws Exception {
        when(ticketService.getTicketDetail(any(), any(), any()))
                .thenThrow(new TicketNotFoundException(ticketId));

        mockMvc.perform(get("/api/tickets/" + ticketId))
                .andExpect(status().isNotFound());
    }

    // Scenario 6: PATCH /api/tickets/{id}/status valid 200
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"IT_STAFF"})
    @DisplayName("PATCH /api/tickets/{id}/status valid → 200")
    void updateStatus_valid_200() throws Exception {
        var updated = new TicketResponse(
                ticketId, "VPN issue", "IN_PROGRESS", "HIGH",
                UUID.randomUUID(), "Network",
                UUID.randomUUID(), null, 1,
                LocalDateTime.now(), LocalDateTime.now()
        );
        when(ticketService.updateStatus(any(), any(), any(), any())).thenReturn(updated);

        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"IN_PROGRESS\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.version").value(1));
    }

    // Scenario 7: PATCH /api/tickets/{id}/status stale version 409
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"IT_STAFF"})
    @DisplayName("PATCH status with stale version → 409 Conflict from optimistic lock handler")
    void updateStatus_staleVersion_409() throws Exception {
        when(ticketService.updateStatus(any(), any(), any(), any()))
                .thenThrow(new org.springframework.orm.ObjectOptimisticLockingFailureException(
                        Ticket.class, ticketId));

        mockMvc.perform(patch("/api/tickets/" + ticketId + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newStatus\":\"IN_PROGRESS\",\"version\":0}"))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").exists());
    }

    // Scenario 8: POST /{id}/comments internal as EMPLOYEE 403
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"EMPLOYEE"})
    @DisplayName("POST /{id}/comments isInternal=true as EMPLOYEE → 403")
    void addComment_internalAsEmployee_403() throws Exception {
        when(ticketService.addComment(any(), any(), any(), any()))
                .thenThrow(new com.techdesk.ticket.ticket.exception.InternalCommentForbiddenException());

        mockMvc.perform(post("/api/tickets/" + ticketId + "/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"commentText\":\"internal note\",\"isInternal\":true}"))
                .andExpect(status().isForbidden());
    }

    // Scenario 9: POST /{id}/comments public 201
    @Test
    @WithMockUser(username = "00000000-0000-0000-0000-000000000001", roles = {"EMPLOYEE"})
    @DisplayName("POST /{id}/comments public comment as EMPLOYEE → 201 Created")
    void addComment_public_201() throws Exception {
        var comment = new CommentResponse(UUID.randomUUID(), UUID.randomUUID(),
                "I am at my desk", false, LocalDateTime.now());
        when(ticketService.addComment(any(), any(), any(), any())).thenReturn(comment);

        mockMvc.perform(post("/api/tickets/" + ticketId + "/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"commentText\":\"I am at my desk\",\"isInternal\":false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentText").value("I am at my desk"))
                .andExpect(jsonPath("$.isInternal").value(false));
    }
}
