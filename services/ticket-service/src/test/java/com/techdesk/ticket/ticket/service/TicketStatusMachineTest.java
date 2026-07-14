package com.techdesk.ticket.ticket.service;

import com.techdesk.ticket.ticket.exception.InvalidStatusTransitionException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure unit test for {@link TicketStatusMachine}. */
class TicketStatusMachineTest {

    private final TicketStatusMachine machine = new TicketStatusMachine();


    // Parameterized happy-path for all valid transitions


    @ParameterizedTest(name = "{0} → {1} as {2} is valid")
    @CsvSource({
            "OPEN,              AUTO_ASSIGNED,           SYSTEM",
            "OPEN,              AUTO_ASSIGNED,           IT_MANAGER",
            "AUTO_ASSIGNED,     IN_PROGRESS,             IT_STAFF",
            "AUTO_ASSIGNED,     IN_PROGRESS,             IT_MANAGER",
            "IN_PROGRESS,       WAITING_FOR_EMPLOYEE,    IT_STAFF",
            "IN_PROGRESS,       WAITING_FOR_APPROVAL,    IT_STAFF",
            "IN_PROGRESS,       ESCALATED,               IT_STAFF",
            "IN_PROGRESS,       RESOLVED,                IT_STAFF",
            "IN_PROGRESS,       RESOLVED,                IT_MANAGER",
            "WAITING_FOR_EMPLOYEE, IN_PROGRESS,          IT_STAFF",
            "WAITING_FOR_APPROVAL, IN_PROGRESS,          IT_MANAGER",
            "ESCALATED,         IN_PROGRESS,             IT_MANAGER",
            "ESCALATED,         RESOLVED,                IT_MANAGER",
            "RESOLVED,          CLOSED,                  EMPLOYEE",
            "RESOLVED,          REOPENED,                EMPLOYEE",
            "RESOLVED,          REOPENED,                IT_MANAGER",
            "REOPENED,          IN_PROGRESS,             IT_STAFF"
    })
    @DisplayName("Valid transitions should pass without exception")
    void validTransitions_shouldNotThrow(String from, String to, String role) {
        assertThatNoException().isThrownBy(() -> machine.validate(from, to, role));
    }


    // Invalid transition


    @Test
    @DisplayName("OPEN → RESOLVED is not a valid transition")
    void invalidTransition_fromOpenToResolved_throws() {
        assertThatThrownBy(() -> machine.validate("OPEN", "RESOLVED", "IT_STAFF"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("OPEN")
                .hasMessageContaining("RESOLVED");
    }

    @Test
    @DisplayName("RESOLVED → OPEN is not a valid transition")
    void invalidTransition_fromResolvedToOpen_throws() {
        assertThatThrownBy(() -> machine.validate("RESOLVED", "OPEN", "IT_MANAGER"))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }


    // Wrong role


    @Test
    @DisplayName("EMPLOYEE cannot move AUTO_ASSIGNED → IN_PROGRESS")
    void wrongRole_employeeCannotPickUpTicket_throws() {
        assertThatThrownBy(() -> machine.validate("AUTO_ASSIGNED", "IN_PROGRESS", "EMPLOYEE"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("EMPLOYEE");
    }

    @Test
    @DisplayName("IT_STAFF cannot move RESOLVED → CLOSED (only EMPLOYEE or IT_MANAGER can confirm)")
    void wrongRole_itStaffCannotCloseTicket_throws() {
        assertThatThrownBy(() -> machine.validate("RESOLVED", "CLOSED", "IT_STAFF"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("IT_STAFF");
    }


    // Terminal states


    @Test
    @DisplayName("CLOSED is terminal — any transition throws")
    void terminalState_closed_throws() {
        assertThatThrownBy(() -> machine.validate("CLOSED", "OPEN", "IT_MANAGER"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("terminal");
    }

    @Test
    @DisplayName("CANCELLED is terminal — any transition throws")
    void terminalState_cancelled_throws() {
        assertThatThrownBy(() -> machine.validate("CANCELLED", "OPEN", "COMPANY_ADMIN"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("terminal");
    }


    // Unknown source state


    @Test
    @DisplayName("Unknown source status throws with descriptive message")
    void unknownSourceStatus_throws() {
        assertThatThrownBy(() -> machine.validate("GHOST_STATUS", "OPEN", "IT_STAFF"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("Unknown");
    }
}
