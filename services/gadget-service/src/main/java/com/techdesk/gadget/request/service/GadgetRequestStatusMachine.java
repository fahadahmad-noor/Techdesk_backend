package com.techdesk.gadget.request.service;

import com.techdesk.gadget.request.exception.InvalidGadgetStateException;

import java.util.Map;
import java.util.Set;

// Validates state transitions for a gadget request to enforce rules at the entity level.
public final class GadgetRequestStatusMachine {

    private GadgetRequestStatusMachine() {} // utility class — no instances

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "REQUESTED",                Set.of("PENDING_MANAGER_APPROVAL", "APPROVED", "CANCELLED"),
            "PENDING_MANAGER_APPROVAL", Set.of("APPROVED", "REJECTED", "CANCELLED"),
            "APPROVED",                 Set.of("IN_PROCUREMENT", "READY_FOR_PICKUP", "CANCELLED"),
            "IN_PROCUREMENT",           Set.of("READY_FOR_PICKUP", "CANCELLED"),
            "READY_FOR_PICKUP",         Set.of("ASSIGNED", "CANCELLED"),
            "ASSIGNED",                 Set.of(),  // terminal
            "REJECTED",                 Set.of(),  // terminal
            "CANCELLED",                Set.of()   // terminal
    );

    // All valid statuses in the gadget request lifecycle.
    public static final Set<String> ALL_STATUSES = TRANSITIONS.keySet();

    // Validates that transitioning from one state to another is legal.
    public static void validate(String from, String to) {
        Set<String> allowed = TRANSITIONS.get(from);
        if (allowed == null) {
            throw new InvalidGadgetStateException("Unknown gadget request status: " + from);
        }
        if (!allowed.contains(to)) {
            throw new InvalidGadgetStateException(
                    "Cannot transition gadget request from " + from + " to " + to
                            + ". Allowed transitions from " + from + ": " + allowed);
        }
    }

    // Returns true if the status is terminal and allows no further transitions.
    public static boolean isTerminal(String status) {
        Set<String> allowed = TRANSITIONS.get(status);
        return allowed != null && allowed.isEmpty();
    }
}
