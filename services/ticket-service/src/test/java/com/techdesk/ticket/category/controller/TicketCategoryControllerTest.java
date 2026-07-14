package com.techdesk.ticket.category.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.common.security.JwtAuthenticationFilter;
import com.techdesk.ticket.category.dto.response.CategoryResponse;
import com.techdesk.ticket.category.dto.response.PriorityPreviewResponse;
import com.techdesk.ticket.category.dto.response.PriorityRuleResponse;
import com.techdesk.ticket.category.exception.CategoryAlreadyExistsException;
import com.techdesk.ticket.category.exception.CategoryNotFoundException;
import com.techdesk.ticket.category.service.PriorityEngine;
import com.techdesk.ticket.category.service.TicketCategoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = TicketCategoryController.class, excludeAutoConfiguration = {SecurityAutoConfiguration.class})
class TicketCategoryControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean TicketCategoryService categoryService;
    @MockBean PriorityEngine priorityEngine;

    private final UUID catId = UUID.randomUUID();

    private CategoryResponse sampleCategory() {
        return new CategoryResponse(catId, "Hardware", "HW issues", LocalDateTime.now());
    }

    // --- Scenario 1: POST /api/ticket-categories valid → 201 ---
    @Test
    void createCategory_valid_201() throws Exception {
        when(categoryService.createCategory(any())).thenReturn(sampleCategory());

        mockMvc.perform(post("/api/ticket-categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hardware\",\"description\":\"HW issues\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Hardware"));
    }

    // --- Scenario 2: POST blank name → 400 ---
    @Test
    void createCategory_blankName_400() throws Exception {
        mockMvc.perform(post("/api/ticket-categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"description\":\"desc\"}"))
                .andExpect(status().isBadRequest());
    }

    // --- Scenario 3: POST duplicate name → 409 ---
    @Test
    void createCategory_duplicate_409() throws Exception {
        when(categoryService.createCategory(any()))
                .thenThrow(new CategoryAlreadyExistsException("Hardware"));

        mockMvc.perform(post("/api/ticket-categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hardware\"}"))
                .andExpect(status().isConflict());
    }

    // --- Scenario 4: GET /api/ticket-categories → 200 paginated ---
    @Test
    void listCategories_200() throws Exception {
        when(categoryService.listCategories(any()))
                .thenReturn(new PageImpl<>(List.of(sampleCategory())));

        mockMvc.perform(get("/api/ticket-categories?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Hardware"));
    }

    // --- Scenario 5: GET /api/ticket-categories/{id} found → 200 ---
    @Test
    void getCategory_found_200() throws Exception {
        when(categoryService.getCategoryById(catId)).thenReturn(sampleCategory());

        mockMvc.perform(get("/api/ticket-categories/" + catId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(catId.toString()));
    }

    // --- Scenario 6: GET /api/ticket-categories/{id} missing → 404 ---
    @Test
    void getCategory_notFound_404() throws Exception {
        when(categoryService.getCategoryById(catId))
                .thenThrow(new CategoryNotFoundException(catId));

        mockMvc.perform(get("/api/ticket-categories/" + catId))
                .andExpect(status().isNotFound());
    }

    // --- Scenario 7: POST /{id}/priority-rules valid → 201 ---
    @Test
    void addRule_valid_201() throws Exception {
        var ruleResp = new PriorityRuleResponse(UUID.randomUUID(), catId,
                List.of("breach"), "Finance", "CRITICAL", 30, true);
        when(categoryService.addPriorityRule(any(), any())).thenReturn(ruleResp);

        mockMvc.perform(post("/api/ticket-categories/" + catId + "/priority-rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keywords\":\"breach\",\"reporterDept\":\"Finance\"," +
                                 "\"resultPriority\":\"CRITICAL\",\"weight\":30}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultPriority").value("CRITICAL"));
    }

    // --- Scenario 8: POST /{id}/priority-rules invalid resultPriority → 400 ---
    @Test
    @DisplayName("POST /{id}/priority-rules invalid resultPriority → 400")
    void addRule_invalidPriority_400() throws Exception {
        mockMvc.perform(post("/api/ticket-categories/" + catId + "/priority-rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resultPriority\":\"INVALID\",\"weight\":10}"))
                .andExpect(status().isBadRequest());
    }

    // --- Scenario 9: POST /api/tickets/priority-preview valid → 200 ---
    @Test
    void priorityPreview_valid_200() throws Exception {
        var preview = new PriorityPreviewResponse(
                "CRITICAL",
                Map.of("CRITICAL", 30, "HIGH", 0, "MEDIUM", 0, "LOW", 0),
                false,
                List.of(UUID.randomUUID()),
                null
        );
        when(priorityEngine.evaluate(any(), any(), any())).thenReturn(preview);

        mockMvc.perform(post("/api/tickets/priority-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoryId\":\"" + catId + "\"," +
                                 "\"description\":\"server breach detected\",\"reporterDept\":\"Finance\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.predictedPriority").value("CRITICAL"))
                .andExpect(jsonPath("$.conflictDetected").value(false));
    }

    // --- Scenario 10: POST /api/tickets/priority-preview missing categoryId → 400 ---
    @Test
    void priorityPreview_missingCategoryId_400() throws Exception {
        mockMvc.perform(post("/api/tickets/priority-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"server breach detected\"}"))
                .andExpect(status().isBadRequest());
    }
}
