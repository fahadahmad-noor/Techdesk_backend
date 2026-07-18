package com.techdesk.ticket.ticket.entity;

import com.techdesk.ticket.category.entity.TicketCategory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** V27 set-once reporting timestamps: first_response_at and resolved_at. */
class TicketResolutionTrackingTest {

    private Ticket newTicket() {
        return new Ticket(UUID.randomUUID(), "Laptop slow", "CPU pegged", "OPEN", "HIGH",
                new TicketCategory(UUID.randomUUID(), "Hardware", "HW issues"), UUID.randomUUID());
    }

    @Test
    @DisplayName("first_response_at is stamped once on first IN_PROGRESS and never overwritten")
    void firstResponseSetOnce() {
        Ticket t = newTicket();
        assertThat(t.getFirstResponseAt()).isNull();

        t.updateStatus("IN_PROGRESS");
        var firstStamp = t.getFirstResponseAt();
        assertThat(firstStamp).isNotNull();

        // WAITING_FOR_EMPLOYEE then back to IN_PROGRESS must NOT move the timestamp.
        t.updateStatus("WAITING_FOR_EMPLOYEE");
        t.updateStatus("IN_PROGRESS");
        assertThat(t.getFirstResponseAt()).isEqualTo(firstStamp);
    }

    @Test
    @DisplayName("resolved_at is stamped once on first RESOLVED and never overwritten")
    void resolvedSetOnce() {
        Ticket t = newTicket();
        t.updateStatus("IN_PROGRESS");
        assertThat(t.getResolvedAt()).isNull();

        t.updateStatus("RESOLVED");
        var firstResolved = t.getResolvedAt();
        assertThat(firstResolved).isNotNull();

        // A REOPEN -> RESOLVED cycle keeps the first-resolution measurement.
        t.updateStatus("REOPENED");
        t.updateStatus("RESOLVED");
        assertThat(t.getResolvedAt()).isEqualTo(firstResolved);
    }

    @Test
    @DisplayName("timestamps stay null while the ticket never enters the tracked states")
    void noStampsWhenNotReached() {
        Ticket t = newTicket();
        t.updateStatus("CANCELLED");
        assertThat(t.getFirstResponseAt()).isNull();
        assertThat(t.getResolvedAt()).isNull();
    }
}
