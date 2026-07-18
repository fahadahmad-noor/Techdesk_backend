package com.techdesk.sla.scheduler;

import com.techdesk.sla.audit.AuditLogService;
import com.techdesk.sla.notify.SlaNotificationDispatcher;
import com.techdesk.sla.workinghours.entity.TenantWorkingHours;
import com.techdesk.sla.workinghours.repository.TenantWorkingHoursRepository;
import com.techdesk.sla.workinghours.service.BusinessHoursCalculator;
import com.techdesk.sla.workinghours.service.TenantHolidayService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Per-tenant SLA scan logic, split out from {@link SlaScheduler} so its {@code @Transactional}
 * boundary is honoured (self-invocation would bypass the proxy). Every method assumes the caller
 * has already set the {@code TenantContext} to the tenant being scanned.
 */
@Service
public class SlaScanService {

    private static final Logger log = LoggerFactory.getLogger(SlaScanService.class);

    // A ticket is "approaching breach" when this many working minutes (or fewer) remain.
    private static final long WARNING_THRESHOLD_MINUTES = 60;

    private final TicketSlaRepository ticketSlaRepository;
    private final TenantWorkingHoursRepository workingHoursRepository;
    private final TenantHolidayService holidayService;
    private final BusinessHoursCalculator calculator;
    private final SlaNotificationDispatcher dispatcher;
    private final AuditLogService auditLogService;
    private final Clock clock;

    public SlaScanService(TicketSlaRepository ticketSlaRepository,
                          TenantWorkingHoursRepository workingHoursRepository,
                          TenantHolidayService holidayService,
                          BusinessHoursCalculator calculator,
                          SlaNotificationDispatcher dispatcher,
                          AuditLogService auditLogService,
                          Clock clock) {
        this.ticketSlaRepository = ticketSlaRepository;
        this.workingHoursRepository = workingHoursRepository;
        this.holidayService = holidayService;
        this.calculator = calculator;
        this.dispatcher = dispatcher;
        this.auditLogService = auditLogService;
        this.clock = clock;
    }

    /**
     * Fires a one-time SLA_WARNING for every open ticket with 60 working minutes or fewer left.
     * Business-hours-aware: a ticket whose remaining time falls outside working hours is not
     * warned until its working-time window actually approaches the deadline.
     */
    @Transactional
    public int scanWarnings() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<TenantWorkingHours> schedule = workingHoursRepository.findAll();
        Set<LocalDate> holidays = holidayService.loadHolidayDates();
        List<TicketSlaView> candidates = ticketSlaRepository.findTicketsNeedingWarningCheck();

        int sent = 0;
        for (TicketSlaView ticket : candidates) {
            long remaining = calculator.getRemainingBusinessMinutes(
                    now, ticket.getSlaDueAt(), schedule, holidays);
            if (remaining >= 0 && remaining <= WARNING_THRESHOLD_MINUTES) {
                dispatcher.dispatchWarning(ticket.getAssignedTo(), ticket.getTitle());
                ticketSlaRepository.markWarningSent(ticket.getId());
                sent++;
            }
        }
        if (sent > 0) {
            log.info("SLA warning scan fired {} warning(s)", sent);
        }
        return sent;
    }

    /**
     * Flags every open ticket whose SLA deadline has already passed as breached (a separate
     * boolean — the ticket status is left untouched), notifies staff/managers, and writes an
     * immutable audit entry. Business-hours pausing is baked into {@code sla_due_at} itself, so
     * this scan simply trusts the stored deadline.
     */
    @Transactional
    public int scanBreaches() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<TicketSlaView> breached = ticketSlaRepository.findTicketsBreached(now);

        for (TicketSlaView ticket : breached) {
            ticketSlaRepository.markBreached(ticket.getId());
            dispatcher.dispatchBreach(ticket.getAssignedTo(), ticket.getTitle());
            auditLogService.record("SLA_BREACHED", "TICKET", ticket.getId());
        }
        if (!breached.isEmpty()) {
            log.info("SLA breach scan flagged {} ticket(s)", breached.size());
        }
        return breached.size();
    }
}
