package com.techdesk.ticket.ticket.service;

import com.techdesk.ticket.ticket.dto.response.CommentResponse;
import com.techdesk.ticket.ticket.entity.Ticket;
import com.techdesk.ticket.ticket.entity.TicketComment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure unit test for the comment visibility filter logic. */
class CommentVisibilityTest {

    private static final String EMPLOYEE_ROLE  = "EMPLOYEE";
    private static final String IT_STAFF_ROLE  = "IT_STAFF";

    /** Replicates the filter logic from TicketService. */
    private List<CommentResponse> filterComments(List<TicketComment> raw, String callerRole) {
        return raw.stream()
                .filter(c -> !EMPLOYEE_ROLE.equals(callerRole) || !c.isInternal())
                .map(CommentResponse::from)
                .toList();
    }

    private List<TicketComment> buildMixed() {
        Ticket ticket = new Ticket(UUID.randomUUID(), "t", "d", "OPEN", "MEDIUM", null, UUID.randomUUID());
        return List.of(
                new TicketComment(UUID.randomUUID(), ticket, UUID.randomUUID(), "Public A",   false),
                new TicketComment(UUID.randomUUID(), ticket, UUID.randomUUID(), "Internal B", true),
                new TicketComment(UUID.randomUUID(), ticket, UUID.randomUUID(), "Public C",   false),
                new TicketComment(UUID.randomUUID(), ticket, UUID.randomUUID(), "Internal D", true)
        );
    }

    @Test
    @DisplayName("EMPLOYEE sees only the 2 public comments — internal notes are hidden")
    void employee_seesOnlyPublicComments() {
        List<CommentResponse> visible = filterComments(buildMixed(), EMPLOYEE_ROLE);

        assertThat(visible).hasSize(2);
        assertThat(visible).allMatch(c -> !c.isInternal());
        assertThat(visible).extracting(CommentResponse::commentText)
                .containsExactly("Public A", "Public C");
    }

    @Test
    @DisplayName("IT_STAFF sees all 4 comments including internal ones")
    void itStaff_seesAllComments() {
        List<CommentResponse> visible = filterComments(buildMixed(), IT_STAFF_ROLE);

        assertThat(visible).hasSize(4);
        assertThat(visible).anyMatch(CommentResponse::isInternal);
    }

    @Test
    @DisplayName("IT_MANAGER sees all 4 comments including internal ones")
    void itManager_seesAllComments() {
        List<CommentResponse> visible = filterComments(buildMixed(), "IT_MANAGER");
        assertThat(visible).hasSize(4);
    }

    @Test
    @DisplayName("Empty comment list → empty result for both roles")
    void emptyList_returnsEmpty() {
        assertThat(filterComments(List.of(), EMPLOYEE_ROLE)).isEmpty();
        assertThat(filterComments(List.of(), IT_STAFF_ROLE)).isEmpty();
    }

    @Test
    @DisplayName("List with only internal comments → EMPLOYEE sees nothing")
    void onlyInternalComments_employeeSeesNothing() {
        Ticket ticket = new Ticket(UUID.randomUUID(), "t", "d", "OPEN", "MEDIUM", null, UUID.randomUUID());
        List<TicketComment> onlyInternal = List.of(
                new TicketComment(UUID.randomUUID(), ticket, UUID.randomUUID(), "Secret", true)
        );

        assertThat(filterComments(onlyInternal, EMPLOYEE_ROLE)).isEmpty();
        assertThat(filterComments(onlyInternal, IT_STAFF_ROLE)).hasSize(1);
    }
}
