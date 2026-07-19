package com.techdesk.notification.notification.service;

import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.notification.NotificationType;
import com.techdesk.notification.notification.dto.response.NotificationResponse;
import com.techdesk.notification.notification.entity.Notification;
import com.techdesk.notification.notification.exception.NotificationNotFoundException;
import com.techdesk.notification.notification.repository.NotificationRepository;
import com.techdesk.notification.notification.repository.NotificationUserRepository;
import com.techdesk.notification.notification.sse.SseNotificationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;
    @Mock
    private NotificationUserRepository userRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private SseNotificationRegistry sseRegistry;

    private NotificationService service;

    private final UUID userId = UUID.randomUUID();
    private final String tenant = "tenant_test";

    @BeforeEach
    void setUp() {
        service = new NotificationService(repository, userRepository, emailService, sseRegistry);
    }

    @Test
    void ingest_persistsNotificationEmailAndPushesSSE() {
        NotificationEventRequest event = new NotificationEventRequest(
                userId, "user@example.com", NotificationType.TICKET_CREATED,
                "Ticket created", "Your ticket is open."
        );
        Notification saved = new Notification(UUID.randomUUID(), userId,
                event.title(), event.message(), event.type());

        when(repository.save(any())).thenReturn(saved);

        service.ingest(event, tenant);

        verify(repository).save(any(Notification.class));
        verify(emailService).send("user@example.com", "Ticket created", "Your ticket is open.");
        verify(sseRegistry).push(eq(tenant), eq(userId), any(NotificationResponse.class));
    }

    @Test
    void ingest_withNullEmail_skipsEmailStillPersistsAndPushes() {
        NotificationEventRequest event = new NotificationEventRequest(
                userId, null, NotificationType.GENERAL, "Info", "A message."
        );
        Notification saved = new Notification(UUID.randomUUID(), userId,
                event.title(), event.message(), event.type());

        when(repository.save(any())).thenReturn(saved);

        service.ingest(event, tenant);

        verify(repository).save(any(Notification.class));
        verifyNoInteractions(emailService);
        verify(sseRegistry).push(eq(tenant), eq(userId), any(NotificationResponse.class));
    }

    @Test
    void markRead_wrongUser_throwsNotFound() {
        UUID notifId = UUID.randomUUID();
        when(repository.findByIdAndUserId(notifId, userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markRead(notifId, userId))
                .isInstanceOf(NotificationNotFoundException.class);
    }

    @Test
    void unreadCount_delegatesToRepository() {
        when(repository.countByUserIdAndIsReadFalse(userId)).thenReturn(5L);

        long count = service.unreadCount(userId);

        assertThat(count).isEqualTo(5L);
    }
}
