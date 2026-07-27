package com.techdesk.notification.notification.service;

import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.notification.notification.dto.response.NotificationResponse;
import com.techdesk.notification.notification.entity.Notification;
import com.techdesk.notification.notification.exception.NotificationNotFoundException;
import com.techdesk.notification.notification.repository.NotificationRepository;
import com.techdesk.notification.notification.sse.SseNotificationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

// Central fan-out hub: persists an in-app notification, sends an email, and pushes an SSE event.
// All three channels fire from a single ingest() call so producers stay dumb — they emit one
// NotificationEventRequest and don't know or care about email vs in-app vs SSE.
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final SseNotificationRegistry sseRegistry;

    public NotificationService(NotificationRepository notificationRepository,
                               EmailService emailService,
                               SseNotificationRegistry sseRegistry) {
        this.notificationRepository = notificationRepository;
        this.emailService = emailService;
        this.sseRegistry = sseRegistry;
    }

    @Transactional
    public void ingest(NotificationEventRequest event, String tenantSchema) {
        // Channel 1: persist in-app notification (source of truth)
        Notification notification = new Notification(
                UUID.randomUUID(),
                event.recipientUserId(),
                event.title(),
                event.message(),
                event.type()
        );
        notification = notificationRepository.save(notification);
        log.info("Notification persisted id={} type={} userId={}", notification.getId(), event.type(), event.recipientUserId());

        NotificationResponse response = NotificationResponse.from(notification);

        // Channel 2: email — best-effort, null email is a valid skip
        if (event.recipientEmail() != null && !event.recipientEmail().isBlank()) {
            emailService.send(event.recipientEmail(), event.title(), event.message());
        }

        // Channel 3: SSE real-time push — tenant-scoped via composite key
        sseRegistry.push(tenantSchema, event.recipientUserId(), response);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listForUser(UUID userId, Pageable pageable) {
        return notificationRepository
                .findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markRead(UUID notificationId, UUID userId) {
        Notification notification = notificationRepository
                .findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));

        notification.markRead();
        return NotificationResponse.from(notificationRepository.save(notification));
    }
}
