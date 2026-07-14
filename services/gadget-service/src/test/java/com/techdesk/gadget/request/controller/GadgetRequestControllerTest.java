package com.techdesk.gadget.request.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.gadget.request.dto.request.CreateGadgetRequest;
import com.techdesk.gadget.request.dto.request.RejectGadgetRequest;
import com.techdesk.gadget.request.dto.response.GadgetRequestResponse;
import com.techdesk.gadget.request.exception.GadgetRequestNotFoundException;
import com.techdesk.gadget.request.exception.InvalidGadgetStateException;
import com.techdesk.gadget.request.service.GadgetRequestService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Controller test to verify HTTP status codes, content types, and error mapping.
@WebMvcTest(GadgetRequestController.class)
@AutoConfigureMockMvc(addFilters = false) // disables security filters for testing
class GadgetRequestControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean GadgetRequestService gadgetRequestService;

    private final UUID requestId = UUID.randomUUID();

    @Test
    @DisplayName("POST /api/gadget-requests — 201 Created on success")
    @WithMockUser(roles = "EMPLOYEE")
    void create_returns201() throws Exception {
        when(gadgetRequestService.create(any()))
                .thenReturn(sampleResponse("PENDING_MANAGER_APPROVAL"));

        mockMvc.perform(post("/api/gadget-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateGadgetRequest("LAPTOP", "Need for development"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gadgetType").value("LAPTOP"))
                .andExpect(jsonPath("$.status").value("PENDING_MANAGER_APPROVAL"));
    }

    @Test
    @DisplayName("POST /api/gadget-requests — 400 Bad Request on missing fields")
    @WithMockUser(roles = "EMPLOYEE")
    void create_missingFields_returns400() throws Exception {
        mockMvc.perform(post("/api/gadget-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/gadget-requests/{id} — 200 on success")
    @WithMockUser(roles = "EMPLOYEE")
    void get_returns200() throws Exception {
        when(gadgetRequestService.get(requestId)).thenReturn(sampleResponse("REQUESTED"));

        mockMvc.perform(get("/api/gadget-requests/{id}", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(requestId.toString()));
    }

    @Test
    @DisplayName("GET /api/gadget-requests/{id} — 404 when not found")
    @WithMockUser(roles = "EMPLOYEE")
    void get_notFound_returns404() throws Exception {
        when(gadgetRequestService.get(requestId))
                .thenThrow(new GadgetRequestNotFoundException("Gadget request not found: " + requestId));

        mockMvc.perform(get("/api/gadget-requests/{id}", requestId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PATCH /api/gadget-requests/{id}/approve — 200 on success")
    @WithMockUser(roles = "IT_MANAGER")
    void approve_returns200() throws Exception {
        when(gadgetRequestService.approve(requestId)).thenReturn(sampleResponse("APPROVED"));

        mockMvc.perform(patch("/api/gadget-requests/{id}/approve", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("PATCH /api/gadget-requests/{id}/reject — 200 with reason")
    @WithMockUser(roles = "IT_MANAGER")
    void reject_returns200() throws Exception {
        when(gadgetRequestService.reject(any(), any())).thenReturn(sampleResponse("REJECTED"));

        mockMvc.perform(patch("/api/gadget-requests/{id}/reject", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new RejectGadgetRequest("Budget exceeded"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    @DisplayName("PATCH /api/gadget-requests/{id}/assign — 409 on invalid state")
    @WithMockUser(roles = "IT_STAFF")
    void assign_invalidState_returns409() throws Exception {
        when(gadgetRequestService.assign(requestId))
                .thenThrow(new InvalidGadgetStateException("Cannot assign from REQUESTED"));

        mockMvc.perform(patch("/api/gadget-requests/{id}/assign", requestId))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("PATCH /api/gadget-requests/{id}/cancel — 200 on success")
    @WithMockUser(roles = "EMPLOYEE")
    void cancel_returns200() throws Exception {
        when(gadgetRequestService.cancel(requestId)).thenReturn(sampleResponse("CANCELLED"));

        mockMvc.perform(patch("/api/gadget-requests/{id}/cancel", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    private GadgetRequestResponse sampleResponse(String status) {
        return new GadgetRequestResponse(
                requestId, UUID.randomUUID(), "LAPTOP", status,
                "Need for development", null, null, null,
                LocalDateTime.now(), LocalDateTime.now());
    }
}
