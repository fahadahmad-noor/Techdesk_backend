package com.techdesk.common.notification;

import java.util.UUID;

/**
 * Wire contract for an internal notification event. Producer services build one of
 * these and POST it to notification-service's internal ingestion endpoint; the
 * consumer persists an in-app notification, sends an email, and pushes an SSE event.
 *
 * <p>Declared in techdesk-common so producers and the consumer share the exact same
 * shape. A null {@code recipientEmail} simply skips the email channel.
 *
 * <p>Targeting: exactly one of {@code recipientUserId} (single user) or
 * {@code recipientRole} (broadcast to every ACTIVE user holding that role in the
 * tenant, e.g. "IT_MANAGER") should be set.
 */
public record NotificationEventRequest(
        UUID recipientUserId,
        String recipientEmail,
        String recipientRole,
        NotificationType type,
        String title,
        String message
) {
    /** Single-recipient shorthand — keeps all pre-broadcast call sites compiling unchanged. */
    public NotificationEventRequest(UUID recipientUserId, String recipientEmail,
                                    NotificationType type, String title, String message) {
        this(recipientUserId, recipientEmail, null, type, title, message);
    }

    /** Role-broadcast factory. */
    public static NotificationEventRequest broadcast(String role, NotificationType type,
                                                     String title, String message) {
        return new NotificationEventRequest(null, null, role, type, title, message);
    }
}
