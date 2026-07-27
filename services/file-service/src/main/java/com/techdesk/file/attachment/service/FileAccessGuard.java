package com.techdesk.file.attachment.service;

import com.techdesk.file.attachment.client.GadgetRequestClient;
import com.techdesk.file.attachment.client.TicketClient;
import com.techdesk.file.attachment.dto.internal.ParentAccessInfo;
import com.techdesk.file.attachment.entity.FileAttachment;
import com.techdesk.file.attachment.exception.FileAccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

// Two-layer authz guard: role check first, then parent-relationship check.
// IT_MANAGER and COMPANY_ADMIN always pass. All others must be the creator or assignee.
@Component
public class FileAccessGuard {

    private final TicketClient ticketClient;
    private final GadgetRequestClient gadgetRequestClient;

    public FileAccessGuard(TicketClient ticketClient,
                           GadgetRequestClient gadgetRequestClient) {
        this.ticketClient = ticketClient;
        this.gadgetRequestClient = gadgetRequestClient;
    }

    public void assertCanRead(FileAttachment attachment, UUID currentUserId) {
        assertCanReadParent(attachment.getParentType(), attachment.getParentId(), currentUserId);
    }

    // Same rule as assertCanRead, but keyed on the parent directly — used by list-by-parent,
    // where every returned row shares one parentType/parentId so there's one check, not one per row.
    public void assertCanReadParent(String parentType, UUID parentId, UUID currentUserId) {
        if (hasElevatedRole()) return;

        ParentAccessInfo info = switch (parentType) {
            case "TICKET"          -> ticketClient.getAccessInfo(parentId);
            case "GADGET_REQUEST"  -> gadgetRequestClient.getAccessInfo(parentId);
            default -> throw new FileAccessDeniedException();
        };

        boolean allowed = switch (parentType) {
            case "TICKET" -> currentUserId.equals(info.reporterId())
                          || currentUserId.equals(info.assignedTo());
            case "GADGET_REQUEST" -> currentUserId.equals(info.ownerId());
            default -> false;
        };

        if (!allowed) {
            throw new FileAccessDeniedException();
        }
    }

    // IT_MANAGER and COMPANY_ADMIN can access any file in their tenant.
    private boolean hasElevatedRole() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        return auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_IT_MANAGER") || a.equals("ROLE_COMPANY_ADMIN")
                            || a.equals("ROLE_SUPER_ADMIN"));
    }
}
