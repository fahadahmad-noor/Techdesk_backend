package com.techdesk.asset.asset.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.techdesk.asset.asset.dto.response.AssetResponse;
import com.techdesk.asset.asset.exception.AssetAlreadyAssignedException;
import com.techdesk.asset.asset.exception.AssetConflictException;
import com.techdesk.asset.asset.exception.AssetExceptionHandler;
import com.techdesk.asset.asset.exception.AssetNotFoundException;
import com.techdesk.asset.asset.service.AssetService;
import com.techdesk.asset.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// WebMvcTest slice for AssetController.
@WebMvcTest(
        controllers = AssetController.class,
        excludeAutoConfiguration = SecurityAutoConfiguration.class,
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = {SecurityConfig.class, com.techdesk.common.security.JwtAuthenticationFilter.class}
        )
)
@Import(AssetExceptionHandler.class)
class AssetControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockBean AssetService assetService;

    private static final String USER = "00000000-0000-0000-0000-000000000001";
    private final UUID assetId = UUID.randomUUID();

    private AssetResponse sample(String status) {
        return new AssetResponse(assetId, "AST-001", "Dell Latitude", "LAPTOP", status,
                null, LocalDate.now(), LocalDate.now().plusYears(1), LocalDateTime.now());
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_STAFF"})
    @DisplayName("POST /api/assets valid → 201 Created")
    void create_valid_201() throws Exception {
        when(assetService.create(any())).thenReturn(sample("AVAILABLE"));

        mockMvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetTag\":\"AST-001\",\"name\":\"Dell Latitude\",\"category\":\"LAPTOP\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assetTag").value("AST-001"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_STAFF"})
    @DisplayName("POST /api/assets blank tag → 400 Bad Request")
    void create_blankTag_400() throws Exception {
        mockMvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetTag\":\"\",\"name\":\"Dell\",\"category\":\"LAPTOP\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_STAFF"})
    @DisplayName("POST /api/assets category unknown to the tenant → 400 Bad Request")
    void create_invalidCategory_400() throws Exception {
        // Category is now validated against the tenant's configurable asset_categories list
        // in AssetService (AssetCategoryService.assertActiveCategory), not a hardcoded DTO
        // pattern, so the 400 comes from the (mocked) service layer here.
        when(assetService.create(any()))
                .thenThrow(new com.techdesk.asset.asset.exception.InvalidAssetCategoryException("SPACESHIP"));

        mockMvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetTag\":\"AST-2\",\"name\":\"Thing\",\"category\":\"SPACESHIP\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_STAFF"})
    @DisplayName("POST /api/assets duplicate tag → 409 Conflict")
    void create_duplicate_409() throws Exception {
        when(assetService.create(any())).thenThrow(new AssetConflictException("AST-001"));

        mockMvc.perform(post("/api/assets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assetTag\":\"AST-001\",\"name\":\"Dell\",\"category\":\"LAPTOP\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_MANAGER"})
    @DisplayName("GET /api/assets → 200 paginated")
    void list_200() throws Exception {
        when(assetService.list(any(), any(), any(), any())).thenReturn(new PageImpl<>(List.of(sample("AVAILABLE"))));

        mockMvc.perform(get("/api/assets?status=AVAILABLE&page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].assetTag").value("AST-001"));
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_STAFF"})
    @DisplayName("GET /api/assets/{id} missing → 404 Not Found")
    void get_missing_404() throws Exception {
        when(assetService.get(any())).thenThrow(new AssetNotFoundException(assetId));

        mockMvc.perform(get("/api/assets/" + assetId))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_STAFF"})
    @DisplayName("PATCH /api/assets/{id}/assign already-assigned → 409 with detailed message")
    void assign_alreadyAssigned_409() throws Exception {
        when(assetService.assign(any(), any(), any()))
                .thenThrow(new AssetAlreadyAssignedException("AST-001", "Ahmed Khan", LocalDateTime.now()));

        mockMvc.perform(patch("/api/assets/" + assetId + "/assign")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("Ahmed Khan")));
    }

    @Test
    @WithMockUser(username = USER, roles = {"IT_STAFF"})
    @DisplayName("PATCH /api/assets/{id}/return → 200")
    void unassign_200() throws Exception {
        when(assetService.unassign(any())).thenReturn(sample("AVAILABLE"));

        mockMvc.perform(patch("/api/assets/" + assetId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    @WithMockUser(username = USER, roles = {"COMPANY_ADMIN"})
    @DisplayName("DELETE /api/assets/{id} → 204 No Content")
    void delete_204() throws Exception {
        mockMvc.perform(delete("/api/assets/" + assetId))
                .andExpect(status().isNoContent());
    }
}
