package com.techdesk.ticket.category.service;

import com.techdesk.ticket.category.dto.request.CreateCategoryRequest;
import com.techdesk.ticket.category.dto.request.CreatePriorityRuleRequest;
import com.techdesk.ticket.category.entity.PriorityRule;
import com.techdesk.ticket.category.entity.TicketCategory;
import com.techdesk.ticket.category.exception.CategoryAlreadyExistsException;
import com.techdesk.ticket.category.exception.CategoryNotFoundException;
import com.techdesk.ticket.category.repository.PriorityRuleRepository;
import com.techdesk.ticket.category.repository.TicketCategoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketCategoryServiceTest {

    @Mock TicketCategoryRepository categoryRepository;
    @Mock PriorityRuleRepository ruleRepository;
    @InjectMocks TicketCategoryService service;

    private TicketCategory buildCategory(String name) {
        return new TicketCategory(UUID.randomUUID(), name, "desc");
    }

    // --- Scenario 1: createCategory happy path ---
    @Test
    @DisplayName("createCategory saves and returns CategoryResponse")
    void createCategory_success() {
        when(categoryRepository.existsByName("Hardware")).thenReturn(false);
        when(categoryRepository.save(any(TicketCategory.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        var result = service.createCategory(new CreateCategoryRequest("Hardware", "HW issues", null));

        assertThat(result.name()).isEqualTo("Hardware");
        assertThat(result.description()).isEqualTo("HW issues");
        verify(categoryRepository).save(any(TicketCategory.class));
    }

    // --- Scenario 2: duplicate name → 409 ---
    @Test
    @DisplayName("createCategory duplicate name → CategoryAlreadyExistsException")
    void createCategory_duplicate_throws409() {
        when(categoryRepository.existsByName("Hardware")).thenReturn(true);

        assertThatThrownBy(() -> service.createCategory(new CreateCategoryRequest("Hardware", null, null)))
                .isInstanceOf(CategoryAlreadyExistsException.class)
                .hasMessageContaining("Hardware");

        verify(categoryRepository, never()).save(any());
    }

    // --- Scenario 3: addPriorityRule category exists ---
    @Test
    @DisplayName("addPriorityRule saves rule with correct categoryId")
    void addPriorityRule_categoryExists_rulesSaved() {
        UUID catId = UUID.randomUUID();
        TicketCategory cat = buildCategory("Security");
        when(categoryRepository.findById(catId)).thenReturn(Optional.of(cat));
        when(ruleRepository.save(any(PriorityRule.class))).thenAnswer(inv -> inv.getArgument(0));

        var req = new CreatePriorityRuleRequest("breach,hack", "Finance", "CRITICAL", 30);
        var result = service.addPriorityRule(catId, req);

        assertThat(result.resultPriority()).isEqualTo("CRITICAL");
        assertThat(result.weight()).isEqualTo(30);
        verify(ruleRepository).save(any(PriorityRule.class));
    }

    // --- Scenario 4: addPriorityRule category not found → 404 ---
    @Test
    @DisplayName("addPriorityRule with unknown categoryId → CategoryNotFoundException")
    void addPriorityRule_categoryNotFound_throws404() {
        UUID catId = UUID.randomUUID();
        when(categoryRepository.findById(catId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.addPriorityRule(catId,
                new CreatePriorityRuleRequest(null, null, "HIGH", 10)))
                .isInstanceOf(CategoryNotFoundException.class);

        verify(ruleRepository, never()).save(any());
    }

    // --- Scenario 5: listCategories paginated ---
    @Test
    @DisplayName("listCategories returns paginated CategoryResponse")
    void listCategories_returnsPaginatedResult() {
        var cats = List.of(buildCategory("Hardware"), buildCategory("Software"));
        when(categoryRepository.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(cats));

        var result = service.listCategories(PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent()).extracting(r -> r.name())
                .containsExactly("Hardware", "Software");
    }

    // --- Scenario 6: deactivateRule sets isActive=false ---
    @Test
    @DisplayName("deactivateRule sets isActive=false and saves")
    void deactivateRule_setsInactive() {
        UUID catId = UUID.randomUUID();
        UUID ruleId = UUID.randomUUID();
        TicketCategory cat = buildCategory("Security");
        PriorityRule rule = new PriorityRule(ruleId, cat, "breach", null, "CRITICAL", 20);

        when(categoryRepository.existsById(catId)).thenReturn(true);
        when(ruleRepository.findById(ruleId)).thenReturn(Optional.of(rule));
        when(ruleRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.deactivateRule(catId, ruleId);

        assertThat(rule.isActive()).isFalse();
        verify(ruleRepository).save(rule);
    }
}
