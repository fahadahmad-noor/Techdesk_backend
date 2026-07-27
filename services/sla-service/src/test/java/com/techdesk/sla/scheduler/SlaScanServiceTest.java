package com.techdesk.sla.scheduler;

import com.techdesk.sla.audit.AuditLogService;
import com.techdesk.sla.notify.SlaNotificationDispatcher;
import com.techdesk.sla.workinghours.repository.TenantWorkingHoursRepository;
import com.techdesk.sla.workinghours.service.BusinessHoursCalculator;
import com.techdesk.sla.workinghours.service.TenantHolidayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SlaScanServiceTest {

    @Mock TicketSlaRepository ticketSlaRepository;
    @Mock TenantWorkingHoursRepository workingHoursRepository;
    @Mock TenantHolidayService holidayService;
    @Mock BusinessHoursCalculator calculator;
    @Mock SlaNotificationDispatcher dispatcher;
    @Mock AuditLogService auditLogService;

    private SlaScanService scanService;

    private final Clock clock = Clock.fixed(
            LocalDateTime.of(2024, 1, 1, 12, 0).atZone(ZoneId.systemDefault()).toInstant(),
            ZoneId.systemDefault());

    @BeforeEach
    void setUp() {
        scanService = new SlaScanService(ticketSlaRepository, workingHoursRepository,
                holidayService, calculator, dispatcher, auditLogService, clock);
    }

    private TicketSlaView ticket(UUID id, UUID assignedTo, LocalDateTime slaDueAt, String title) {
        TicketSlaView t = mock(TicketSlaView.class);
        lenient().when(t.getId()).thenReturn(id);
        lenient().when(t.getAssignedTo()).thenReturn(assignedTo);
        lenient().when(t.getSlaDueAt()).thenReturn(slaDueAt);
        lenient().when(t.getTitle()).thenReturn(title);
        return t;
    }

    // Scenario: breach detection flags the ticket, notifies, and writes an audit entry.
    @Test
    @DisplayName("scanBreaches — flags breach, notifies, audits")
    void scanBreaches_flagsAndNotifies() {
        UUID id = UUID.randomUUID();
        UUID staff = UUID.randomUUID();
        TicketSlaView t = ticket(id, staff, LocalDateTime.of(2024, 1, 1, 11, 50), "VPN down");
        when(ticketSlaRepository.findTicketsBreached(any())).thenReturn(List.of(t));

        int count = scanService.scanBreaches();

        assertThat(count).isEqualTo(1);
        verify(ticketSlaRepository).markBreached(id);
        verify(dispatcher).dispatchBreach(staff, "VPN down");
        verify(auditLogService).record("SLA_BREACHED", "TICKET", id);
    }

    // Scenario: a ticket within the 60-minute working window gets exactly one warning.
    @Test
    @DisplayName("scanWarnings — fires warning once and marks warning_sent")
    void scanWarnings_firesOnce() {
        UUID id = UUID.randomUUID();
        UUID staff = UUID.randomUUID();
        TicketSlaView t = ticket(id, staff, LocalDateTime.of(2024, 1, 1, 12, 30), "Laptop slow");
        when(workingHoursRepository.findAll()).thenReturn(List.of());
        when(holidayService.loadHolidayDates()).thenReturn(Set.of());
        when(ticketSlaRepository.findTicketsNeedingWarningCheck()).thenReturn(List.of(t));
        when(calculator.getRemainingBusinessMinutes(any(), any(), any(), any())).thenReturn(30L);

        int sent = scanService.scanWarnings();

        assertThat(sent).isEqualTo(1);
        verify(dispatcher).dispatchWarning(staff, "Laptop slow");
        verify(ticketSlaRepository).markWarningSent(id);
    }

    // Scenario: idempotency — once warning_sent is true the query no longer returns the ticket,
    // so a second scan sends nothing (no duplicate warning).
    @Test
    @DisplayName("scanWarnings — no duplicate on second run once warning_sent is true")
    void scanWarnings_noDuplicate() {
        UUID id = UUID.randomUUID();
        TicketSlaView t = ticket(id, UUID.randomUUID(), LocalDateTime.of(2024, 1, 1, 12, 30), "Printer");
        when(workingHoursRepository.findAll()).thenReturn(List.of());
        when(holidayService.loadHolidayDates()).thenReturn(Set.of());
        when(ticketSlaRepository.findTicketsNeedingWarningCheck())
                .thenReturn(List.of(t))   // first scan: candidate present
                .thenReturn(List.of());   // second scan: already warned → filtered out by query
        when(calculator.getRemainingBusinessMinutes(any(), any(), any(), any())).thenReturn(30L);

        scanService.scanWarnings();
        scanService.scanWarnings();

        verify(dispatcher, times(1)).dispatchWarning(any(), any());
        verify(ticketSlaRepository, times(1)).markWarningSent(id);
    }

    // Scenario: business-hours awareness — remaining working time is still > 60 minutes,
    // so no warning fires even though the candidate is open.
    @Test
    @DisplayName("scanWarnings — business hours: no warning when >60 working minutes remain")
    void scanWarnings_businessHoursSuppressesEarlyWarning() {
        TicketSlaView t = ticket(UUID.randomUUID(), UUID.randomUUID(),
                LocalDateTime.of(2024, 1, 8, 11, 0), "Monitor");
        when(workingHoursRepository.findAll()).thenReturn(List.of());
        when(holidayService.loadHolidayDates()).thenReturn(Set.of());
        when(ticketSlaRepository.findTicketsNeedingWarningCheck()).thenReturn(List.of(t));
        when(calculator.getRemainingBusinessMinutes(any(), any(), any(), any())).thenReturn(200L);

        int sent = scanService.scanWarnings();

        assertThat(sent).isZero();
        verify(dispatcher, never()).dispatchWarning(any(), any());
        verify(ticketSlaRepository, never()).markWarningSent(any());
    }

    // Scenario: nothing breached → no side effects.
    @Test
    @DisplayName("scanBreaches — empty candidate set does nothing")
    void scanBreaches_empty() {
        when(ticketSlaRepository.findTicketsBreached(any())).thenReturn(List.of());
        int count = scanService.scanBreaches();
        assertThat(count).isZero();
        verify(dispatcher, never()).dispatchBreach(any(), any());
        verify(auditLogService, never()).record(any(), any(), any());
    }
}
