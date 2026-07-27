package com.techdesk.sla.policy.service;

import com.techdesk.sla.policy.dto.SlaPolicyResponse;
import com.techdesk.sla.workinghours.entity.TenantWorkingHours;
import com.techdesk.sla.workinghours.repository.TenantWorkingHoursRepository;
import com.techdesk.sla.workinghours.service.BusinessHoursCalculator;
import com.techdesk.sla.workinghours.service.TenantHolidayService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Computes the business-hours-aware SLA resolution deadline for a ticket at creation time.
 *
 * <p>Previously ticket-service stamped a naive {@code now + resolutionHours} calendar deadline and
 * left a comment claiming "the business-hours-aware refinement lives in sla-service" — but nothing
 * actually did that refinement, so a ticket filed Friday 5pm with a 4h SLA showed as breached over
 * the weekend. This service closes that gap: it looks up the policy, then runs the tenant's working
 * hours + holidays through {@link BusinessHoursCalculator} so the returned deadline only counts
 * working time.
 */
@Service
public class SlaDeadlineService {

    private final SlaPolicyService policyService;
    private final TenantWorkingHoursRepository workingHoursRepository;
    private final TenantHolidayService holidayService;
    private final BusinessHoursCalculator calculator;
    private final Clock clock;

    public SlaDeadlineService(SlaPolicyService policyService,
                              TenantWorkingHoursRepository workingHoursRepository,
                              TenantHolidayService holidayService,
                              BusinessHoursCalculator calculator,
                              Clock clock) {
        this.policyService = policyService;
        this.workingHoursRepository = workingHoursRepository;
        this.holidayService = holidayService;
        this.calculator = calculator;
        this.clock = clock;
    }

    /**
     * Returns the business-hours-aware resolution deadline for a category + priority, or empty when
     * no SLA policy is configured (caller then creates the ticket without a deadline, unchanged).
     */
    @Transactional(readOnly = true)
    public Optional<LocalDateTime> computeDeadline(UUID categoryId, String priority) {
        Optional<SlaPolicyResponse> policy = policyService.getPolicyByCategoryAndPriority(categoryId, priority);
        if (policy.isEmpty()) {
            return Optional.empty();
        }
        int resolutionHours = policy.get().resolutionTimeHours();

        LocalDateTime start = LocalDateTime.now(clock);
        List<TenantWorkingHours> schedule = workingHoursRepository.findAll();
        Set<LocalDate> holidays = holidayService.loadHolidayDates();

        return Optional.of(calculator.calculateSlaDeadline(start, resolutionHours, schedule, holidays));
    }
}
