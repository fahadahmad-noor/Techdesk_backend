package com.techdesk.ticket.ticket.service;

import com.techdesk.ticket.ticket.exception.InvalidStatusTransitionException;

import java.util.Map;
import java.util.Set;

/** Stateless ticket status transition validator. */
public class TicketStatusMachine {

        /**
         * Allowed transitions: from-status → set of (to-status, required-role) pairs.
         */
        private static final Map<String, Map<String, Set<String>>> TRANSITIONS;

        static {
                TRANSITIONS = Map.of(
                                "OPEN", Map.of(
                                                "AUTO_ASSIGNED", Set.of("SYSTEM", "COMPANY_ADMIN", "IT_MANAGER")),
                                "AUTO_ASSIGNED", Map.of(
                                                "IN_PROGRESS", Set.of("IT_STAFF", "IT_MANAGER")),
                                "IN_PROGRESS", Map.of(
                                                "WAITING_FOR_EMPLOYEE", Set.of("IT_STAFF", "IT_MANAGER"),
                                                "WAITING_FOR_APPROVAL", Set.of("IT_STAFF", "IT_MANAGER"),
                                                "ESCALATED", Set.of("IT_STAFF", "IT_MANAGER"),
                                                "RESOLVED", Set.of("IT_STAFF", "IT_MANAGER")),
                                "WAITING_FOR_EMPLOYEE", Map.of(
                                                "IN_PROGRESS", Set.of("IT_STAFF", "IT_MANAGER")),
                                "WAITING_FOR_APPROVAL", Map.of(
                                                "IN_PROGRESS", Set.of("IT_MANAGER", "COMPANY_ADMIN")),
                                "ESCALATED", Map.of(
                                                "IN_PROGRESS", Set.of("IT_MANAGER", "COMPANY_ADMIN"),
                                                "RESOLVED", Set.of("IT_MANAGER", "COMPANY_ADMIN")),
                                "RESOLVED", Map.of(
                                                "CLOSED", Set.of("EMPLOYEE", "IT_MANAGER", "COMPANY_ADMIN"),
                                                "REOPENED", Set.of("IT_MANAGER", "COMPANY_ADMIN", "EMPLOYEE")),
                                "REOPENED", Map.of(
                                                "IN_PROGRESS", Set.of("IT_STAFF", "IT_MANAGER")),
                                // CLOSED and CANCELLED are terminal
                                "CLOSED", Map.of(),
                                "CANCELLED", Map.of());
        }

        /**
         * Validates that the requested status transition is permitted for the given
         * role.
         *
         * @param from current ticket status
         * @param to   requested new status
         * @param role caller's role (from JWT claim)
         * @throws InvalidStatusTransitionException if the transition is not allowed
         */
        public void validate(String from, String to, String role) {
                Map<String, Set<String>> allowedTargets = TRANSITIONS.get(from);

                if (allowedTargets == null) {
                        throw new InvalidStatusTransitionException(
                                        String.format("Unknown source status '%s'", from));
                }

                if (allowedTargets.isEmpty()) {
                        throw new InvalidStatusTransitionException(
                                        String.format("Status '%s' is terminal — no further transitions are allowed",
                                                        from));
                }

                Set<String> allowedRoles = allowedTargets.get(to);

                if (allowedRoles == null) {
                        throw new InvalidStatusTransitionException(
                                        String.format("Transition from '%s' to '%s' is not permitted", from, to));
                }

                if (!allowedRoles.contains(role)) {
                        throw new InvalidStatusTransitionException(
                                        String.format("Role '%s' is not authorised to transition a ticket from '%s' to '%s'",
                                                        role, from, to));
                }
        }
}
