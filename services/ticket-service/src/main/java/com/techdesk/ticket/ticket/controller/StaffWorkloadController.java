package com.techdesk.ticket.ticket.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.ticket.assignment.entity.AssignmentUser;
import com.techdesk.ticket.assignment.repository.AssignmentUserRepository;
import com.techdesk.ticket.ticket.repository.TicketRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Manager view: current open-ticket count per active IT staff member (roadmap "staff
 * workload"). Kept as its own controller so the literal path never collides with
 * TicketController's /{id} mapping.
 */
@RestController
@RequestMapping("/api/tickets/staff-workload")
public class StaffWorkloadController {

    /** Mirrors AutoAssignmentEngine.NON_TERMINAL_STATUSES — tickets still counting as load. */
    private static final Set<String> ACTIVE_STATUSES = Set.of(
            "OPEN", "AUTO_ASSIGNED", "IN_PROGRESS", "WAITING_FOR_EMPLOYEE",
            "WAITING_FOR_APPROVAL", "ESCALATED", "REOPENED");

    private final AssignmentUserRepository userRepository;
    private final TicketRepository ticketRepository;

    public StaffWorkloadController(AssignmentUserRepository userRepository,
                                   TicketRepository ticketRepository) {
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
    }

    public record StaffWorkloadResponse(UUID staffId, String staffName, long openCount) {}

    @GetMapping
    @RequiresPermission("TICKET_REASSIGN")
    public ResponseEntity<List<StaffWorkloadResponse>> workload() {
        List<AssignmentUser> staff = userRepository.findByRoleAndStatus("IT_STAFF", "ACTIVE");
        List<StaffWorkloadResponse> rows = staff.stream()
                .map(s -> new StaffWorkloadResponse(
                        s.getId(),
                        joinName(s.getFirstName(), s.getLastName()),
                        ticketRepository.countActiveByAssignedTo(s.getId(), ACTIVE_STATUSES)))
                .sorted((a, b) -> Long.compare(b.openCount(), a.openCount()))
                .toList();
        return ResponseEntity.ok(rows);
    }

    private static String joinName(String first, String last) {
        String name = ((first != null ? first : "") + " " + (last != null ? last : "")).trim();
        return name.isEmpty() ? "Unnamed staff" : name;
    }
}
