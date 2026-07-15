package com.techdesk.file.attachment.service;

import com.techdesk.file.attachment.client.GadgetRequestClient;
import com.techdesk.file.attachment.client.TicketClient;
import com.techdesk.file.attachment.dto.internal.ParentAccessInfo;
import com.techdesk.file.attachment.entity.FileAttachment;
import com.techdesk.file.attachment.exception.FileAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class FileAccessGuardTest {

    @Mock TicketClient ticketClient;
    @Mock GadgetRequestClient gadgetRequestClient;

    @InjectMocks FileAccessGuard guard;

    private final UUID reporterId    = UUID.randomUUID();
    private final UUID assignedTo    = UUID.randomUUID();
    private final UUID ownerId       = UUID.randomUUID();
    private final UUID unrelatedUser = UUID.randomUUID();
    private final UUID ticketId      = UUID.randomUUID();
    private final UUID gadgetId      = UUID.randomUUID();

    private FileAttachment ticketAttachment;
    private FileAttachment gadgetAttachment;

    @BeforeEach
    void setUp() {
        ticketAttachment = FileAttachment.create("TICKET", ticketId, reporterId,
                "file.pdf", "/path", "application/pdf", 1000);
        gadgetAttachment = FileAttachment.create("GADGET_REQUEST", gadgetId, ownerId,
                "img.png", "/path", "image/png", 500);

        // lenient: elevated-role tests skip Feign calls entirely, so stubs are not always consumed.
        Mockito.lenient().when(ticketClient.getAccessInfo(ticketId))
                .thenReturn(new ParentAccessInfo(reporterId, assignedTo, null));
        Mockito.lenient().when(gadgetRequestClient.getAccessInfo(gadgetId))
                .thenReturn(new ParentAccessInfo(null, null, ownerId));
    }

    @Test
    @DisplayName("Ticket reporter can download the attachment")
    void ticketReporter_allowed() {
        authenticate(reporterId, "ROLE_EMPLOYEE");
        assertThatNoException().isThrownBy(() -> guard.assertCanRead(ticketAttachment, reporterId));
    }

    @Test
    @DisplayName("Assigned IT staff can download a ticket attachment")
    void assignedItStaff_allowed() {
        authenticate(assignedTo, "ROLE_IT_STAFF");
        assertThatNoException().isThrownBy(() -> guard.assertCanRead(ticketAttachment, assignedTo));
    }

    @Test
    @DisplayName("IT_MANAGER bypasses relationship check entirely")
    void itManager_allowed() {
        UUID managerId = UUID.randomUUID();
        authenticate(managerId, "ROLE_IT_MANAGER");
        assertThatNoException().isThrownBy(() -> guard.assertCanRead(ticketAttachment, managerId));
    }

    @Test
    @DisplayName("COMPANY_ADMIN bypasses relationship check entirely")
    void companyAdmin_allowed() {
        UUID adminId = UUID.randomUUID();
        authenticate(adminId, "ROLE_COMPANY_ADMIN");
        assertThatNoException().isThrownBy(() -> guard.assertCanRead(ticketAttachment, adminId));
    }

    @Test
    @DisplayName("Unrelated same-tenant EMPLOYEE is denied")
    void unrelatedEmployee_denied() {
        authenticate(unrelatedUser, "ROLE_EMPLOYEE");
        assertThatThrownBy(() -> guard.assertCanRead(ticketAttachment, unrelatedUser))
                .isInstanceOf(FileAccessDeniedException.class);
    }

    @Test
    @DisplayName("Gadget request owner can download its attachment")
    void gadgetOwner_allowed() {
        authenticate(ownerId, "ROLE_EMPLOYEE");
        assertThatNoException().isThrownBy(() -> guard.assertCanRead(gadgetAttachment, ownerId));
    }

    @Test
    @DisplayName("Non-owner employee is denied gadget attachment")
    void gadgetNonOwner_denied() {
        authenticate(unrelatedUser, "ROLE_EMPLOYEE");
        assertThatThrownBy(() -> guard.assertCanRead(gadgetAttachment, unrelatedUser))
                .isInstanceOf(FileAccessDeniedException.class);
    }

    private void authenticate(UUID userId, String role) {
        var auth = new UsernamePasswordAuthenticationToken(
                userId.toString(), null, List.of(new SimpleGrantedAuthority(role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
