package com.techdesk.common.notification;

import java.util.UUID;

/**
 * Wire contract for an internal notification event. Producer services build one of
 * these and POST it to notification-service's internal ingestion endpoint; the
 * consumer persists an in-app notification, sends an email, and pushes an SSE event.
 *
 * <p>Declared in techdesk-common so producers and the consumer share the exact same
 * shape. A null {@code recipientEmail} simply skips the email channel.
 */
public record NotificationEventRequest(
        UUID recipientUserId,
        String recipientEmail,
        NotificationType type,
        String title,
        String message
) {}
