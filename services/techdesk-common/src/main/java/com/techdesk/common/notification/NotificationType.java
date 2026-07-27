package com.techdesk.common.notification;

/**
 * Canonical set of notification events fired across services. Shared here so that
 * every producer (ticket-, asset-, gadget-service) and the notification-service
 * consumer agree on one wire contract without a circular Maven dependency.
 *
 * <p>Values not yet produced in the current phase (e.g. {@code SLA_WARNING}) are
 * declared ahead of their producers so the enum is stable across phases.
 */
public enum NotificationType {
    TICKET_CREATED,
    TICKET_ASSIGNED,
    TICKET_RESOLVED,
    COMMENT_ADDED,
    GADGET_REQUEST_APPROVED,
    GADGET_REQUEST_REJECTED,
    WARRANTY_EXPIRY,
    SLA_WARNING,
    SLA_BREACHED,
    GENERAL
}
