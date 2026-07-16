package com.techdesk.ticket.category.service;

import com.techdesk.ticket.category.dto.request.CreateCategoryRequest;
import com.techdesk.ticket.category.dto.request.CreatePriorityRuleRequest;
import com.techdesk.ticket.category.dto.response.CategoryResponse;
import com.techdesk.ticket.category.dto.response.PriorityRuleResponse;
import com.techdesk.ticket.category.entity.PriorityRule;
import com.techdesk.ticket.category.entity.TicketCategory;
import com.techdesk.ticket.category.exception.CategoryAlreadyExistsException;
import com.techdesk.ticket.category.exception.CategoryNotFoundException;
import com.techdesk.ticket.category.exception.PriorityRuleNotFoundException;
import com.techdesk.ticket.category.repository.PriorityRuleRepository;
import com.techdesk.ticket.category.repository.TicketCategoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class TicketCategoryService {

    private static final Logger log = LoggerFactory.getLogger(TicketCategoryService.class);

    private final TicketCategoryRepository categoryRepository;
    private final PriorityRuleRepository ruleRepository;

    public TicketCategoryService(TicketCategoryRepository categoryRepository,
                                  PriorityRuleRepository ruleRepository) {
        this.categoryRepository = categoryRepository;
        this.ruleRepository = ruleRepository;
    }

    public CategoryResponse createCategory(CreateCategoryRequest req) {
        if (categoryRepository.existsByName(req.name())) {
            throw new CategoryAlreadyExistsException(req.name());
        }
        var category = new TicketCategory(UUID.randomUUID(), req.name(), req.description(), req.requiredSkill());
        var saved = categoryRepository.save(category);
        log.info("Created ticket category id={} name={}", saved.getId(), saved.getName());
        return CategoryResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Page<CategoryResponse> listCategories(Pageable pageable) {
        return categoryRepository.findAll(pageable).map(CategoryResponse::from);
    }

    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(UUID id) {
        return CategoryResponse.from(
                categoryRepository.findById(id)
                        .orElseThrow(() -> new CategoryNotFoundException(id)));
    }

    public PriorityRuleResponse addPriorityRule(UUID categoryId, CreatePriorityRuleRequest req) {
        var category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new CategoryNotFoundException(categoryId));

        var rule = new PriorityRule(
                UUID.randomUUID(),
                category,
                req.keywords(),
                req.reporterDept(),
                req.resultPriority(),
                req.weight()
        );
        var saved = ruleRepository.save(rule);
        log.info("Added priority rule id={} to category={}", saved.getId(), categoryId);
        return PriorityRuleResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PriorityRuleResponse> listRulesForCategory(UUID categoryId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new CategoryNotFoundException(categoryId);
        }
        return ruleRepository.findByCategoryId(categoryId)
                .stream()
                .map(PriorityRuleResponse::from)
                .toList();
    }

    public void deactivateRule(UUID categoryId, UUID ruleId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new CategoryNotFoundException(categoryId);
        }
        var rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> new PriorityRuleNotFoundException(ruleId));
        rule.setIsActive(false);
        ruleRepository.save(rule);
        log.info("Deactivated priority rule id={}", ruleId);
    }
}
