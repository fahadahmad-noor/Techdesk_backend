package com.techdesk.gadget.request.service;

import com.techdesk.gadget.request.exception.InvalidGadgetStateException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

/** Unit test — no Spring context. Exhaustively validates the gadget request state machine. */
class GadgetRequestStatusMachineTest {

    // --- Valid transitions ---

    @ParameterizedTest(name = "{0} → {1}")
    @DisplayName("All valid transitions are allowed")
    @CsvSource({
            "REQUESTED, PENDING_MANAGER_APPROVAL",
            "REQUESTED, APPROVED",
            "REQUESTED, CANCELLED",
            "PENDING_MANAGER_APPROVAL, APPROVED",
            "PENDING_MANAGER_APPROVAL, REJECTED",
            "PENDING_MANAGER_APPROVAL, CANCELLED",
            "APPROVED, IN_PROCUREMENT",
            "APPROVED, READY_FOR_PICKUP",
            "APPROVED, CANCELLED",
            "IN_PROCUREMENT, READY_FOR_PICKUP",
            "IN_PROCUREMENT, CANCELLED",
            "READY_FOR_PICKUP, ASSIGNED",
            "READY_FOR_PICKUP, CANCELLED"
    })
    void validTransition_doesNotThrow(String from, String to) {
        assertThatCode(() -> GadgetRequestStatusMachine.validate(from, to))
                .doesNotThrowAnyException();
    }

    // --- Invalid transitions ---

    @ParameterizedTest(name = "{0} → {1}")
    @DisplayName("Invalid transitions throw InvalidGadgetStateException")
    @CsvSource({
            "REQUESTED, REJECTED",
            "REQUESTED, IN_PROCUREMENT",
            "REQUESTED, READY_FOR_PICKUP",
            "REQUESTED, ASSIGNED",
            "PENDING_MANAGER_APPROVAL, IN_PROCUREMENT",
            "PENDING_MANAGER_APPROVAL, READY_FOR_PICKUP",
            "PENDING_MANAGER_APPROVAL, ASSIGNED",
            "APPROVED, APPROVED",
            "APPROVED, REJECTED",
            "APPROVED, ASSIGNED",
            "IN_PROCUREMENT, APPROVED",
            "IN_PROCUREMENT, ASSIGNED",
            "READY_FOR_PICKUP, APPROVED",
            "READY_FOR_PICKUP, IN_PROCUREMENT"
    })
    void invalidTransition_throws(String from, String to) {
        assertThatThrownBy(() -> GadgetRequestStatusMachine.validate(from, to))
                .isInstanceOf(InvalidGadgetStateException.class)
                .hasMessageContaining(from)
                .hasMessageContaining(to);
    }

    // --- Terminal states ---

    @ParameterizedTest(name = "{0} is terminal — cannot transition to any other status")
    @DisplayName("Terminal states reject all transitions")
    @CsvSource({
            "ASSIGNED, REQUESTED",
            "ASSIGNED, CANCELLED",
            "REJECTED, REQUESTED",
            "REJECTED, APPROVED",
            "CANCELLED, REQUESTED",
            "CANCELLED, APPROVED"
    })
    void terminalState_rejectsAllTransitions(String from, String to) {
        assertThatThrownBy(() -> GadgetRequestStatusMachine.validate(from, to))
                .isInstanceOf(InvalidGadgetStateException.class);
    }

    @Test
    @DisplayName("isTerminal returns true for ASSIGNED, REJECTED, CANCELLED")
    void isTerminal_correctForAllStatuses() {
        assertThat(GadgetRequestStatusMachine.isTerminal("ASSIGNED")).isTrue();
        assertThat(GadgetRequestStatusMachine.isTerminal("REJECTED")).isTrue();
        assertThat(GadgetRequestStatusMachine.isTerminal("CANCELLED")).isTrue();

        assertThat(GadgetRequestStatusMachine.isTerminal("REQUESTED")).isFalse();
        assertThat(GadgetRequestStatusMachine.isTerminal("PENDING_MANAGER_APPROVAL")).isFalse();
        assertThat(GadgetRequestStatusMachine.isTerminal("APPROVED")).isFalse();
        assertThat(GadgetRequestStatusMachine.isTerminal("IN_PROCUREMENT")).isFalse();
        assertThat(GadgetRequestStatusMachine.isTerminal("READY_FOR_PICKUP")).isFalse();
    }

    @Test
    @DisplayName("Unknown source status throws with descriptive message")
    void unknownStatus_throws() {
        assertThatThrownBy(() -> GadgetRequestStatusMachine.validate("INVALID", "APPROVED"))
                .isInstanceOf(InvalidGadgetStateException.class)
                .hasMessageContaining("Unknown");
    }
}
