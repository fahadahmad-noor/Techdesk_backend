package com.techdesk.sla.policy.service;

import com.techdesk.sla.audit.AuditLogService;
import com.techdesk.sla.policy.dto.SlaPolicyRequest;
import com.techdesk.sla.policy.dto.SlaPolicyResponse;
import com.techdesk.sla.policy.entity.SlaPolicy;
import com.techdesk.sla.policy.exception.SlaPolicyNotFoundException;
import com.techdesk.sla.policy.repository.SlaPolicyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages SLA policies per tenant. Create is an upsert keyed on (category, priority)
 * so re-posting the same pair updates the existing policy rather than violating the
 * UNIQUE constraint from V10.
 */
@Service
@Transactional
public class SlaPolicyService {

    private static final Logger log = LoggerFactory.getLogger(SlaPolicyService.class);

    private final SlaPolicyRepository repository;
    private final AuditLogService auditLogService;

    public SlaPolicyService(SlaPolicyRepository repository, AuditLogService auditLogService) {
        this.repository = repository;
        this.auditLogService = auditLogService;
    }

    // Upsert by category + priority.
    public SlaPolicyResponse createOrUpdatePolicy(SlaPolicyRequest req) {
        SlaPolicy policy = repository
                .findByCategoryIdAndPriority(req.categoryId(), req.priority())
                .map(existing -> {
                    existing.updateTimes(req.responseTimeHours(), req.resolutionTimeHours());
                    return existing;
                })
                .orElseGet(() -> new SlaPolicy(
                        UUID.randomUUID(),
                        req.categoryId(),
                        req.priority(),
                        req.responseTimeHours(),
                        req.resolutionTimeHours()
                ));

        SlaPolicy saved = repository.save(policy);
        auditLogService.record("SLA_POLICY_SAVED", "SLA_POLICY", saved.getId());
        log.info("SLA policy saved id={} category={} priority={} resolutionHours={}",
                saved.getId(), saved.getCategoryId(), saved.getPriority(), saved.getResolutionTimeHours());
        return SlaPolicyResponse.from(saved);
    }

    public void deletePolicy(UUID id) {
        if (!repository.existsById(id)) {
            throw new SlaPolicyNotFoundException(id);
        }
        repository.deleteById(id);
        auditLogService.record("SLA_POLICY_DELETED", "SLA_POLICY", id);
        log.info("SLA policy deleted id={}", id);
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> getPoliciesByCategory(UUID categoryId) {
        return repository.findAllByCategoryId(categoryId).stream()
                .map(SlaPolicyResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SlaPolicyResponse> getAllPolicies() {
        return repository.findAll().stream()
                .map(SlaPolicyResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<SlaPolicyResponse> getPolicyByCategoryAndPriority(UUID categoryId, String priority) {
        return repository.findByCategoryIdAndPriority(categoryId, priority)
                .map(SlaPolicyResponse::from);
    }
}
