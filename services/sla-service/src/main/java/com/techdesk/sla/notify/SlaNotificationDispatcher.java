package com.techdesk.sla.notify;

import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.notification.NotificationType;
import com.techdesk.sla.client.NotificationClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Fans SLA notifications out to the assigned IT staff member and every IT_MANAGER in the
 * current tenant schema. Best-effort: a notification-service outage must never break the
 * SLA scan (the breach flag is still persisted).
 */
@Service
public class SlaNotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(SlaNotificationDispatcher.class);
    private static final String ROLE_IT_MANAGER = "IT_MANAGER";

    private final NotificationClient notificationClient;
    private final UserViewRepository userViewRepository;

    public SlaNotificationDispatcher(NotificationClient notificationClient,
                                     UserViewRepository userViewRepository) {
        this.notificationClient = notificationClient;
        this.userViewRepository = userViewRepository;
    }

    public void dispatchWarning(UUID assignedTo, String ticketTitle) {
        String title = "SLA deadline approaching";
        String message = "Ticket '" + ticketTitle + "' SLA deadline is in less than 1 hour.";
        dispatch(assignedTo, NotificationType.SLA_WARNING, title, message);
    }

    public void dispatchBreach(UUID assignedTo, String ticketTitle) {
        String title = "SLA breached";
        String message = "Ticket '" + ticketTitle + "' has breached its SLA deadline.";
        dispatch(assignedTo, NotificationType.SLA_BREACHED, title, message);
    }

    private void dispatch(UUID assignedTo, NotificationType type, String title, String message) {
        Set<UUID> recipients = new HashSet<>();
        List<NotificationEventRequest> events = new ArrayList<>();

        if (assignedTo != null && recipients.add(assignedTo)) {
            events.add(new NotificationEventRequest(assignedTo, null, type, title, message));
        }
        // Every IT manager in the tenant is also alerted.
        for (UserView manager : userViewRepository.findByRole(ROLE_IT_MANAGER)) {
            if (recipients.add(manager.getId())) {
                events.add(new NotificationEventRequest(
                        manager.getId(), manager.getEmail(), type, title, message));
            }
        }

        for (NotificationEventRequest event : events) {
            try {
                notificationClient.send(event);
            } catch (Exception ex) {
                log.warn("Failed to send {} notification to {}: {}",
                        type, event.recipientUserId(), ex.getMessage());
            }
        }
    }
}
