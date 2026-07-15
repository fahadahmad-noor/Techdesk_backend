package com.techdesk.notification.notification.entity;

import com.techdesk.common.notification.NotificationType;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private NotificationType type;

    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Notification() {}

    public Notification(UUID id, UUID userId, String title, String message, NotificationType type) {
        this.id = id;
        this.userId = userId;
        this.title = title;
        this.message = message;
        this.type = type;
    }

    public void markRead() {
        this.isRead = true;
    }

    public UUID getId()                  { return id; }
    public UUID getUserId()              { return userId; }
    public String getTitle()             { return title; }
    public String getMessage()           { return message; }
    public NotificationType getType()    { return type; }
    public boolean isRead()              { return isRead; }
    public LocalDateTime getCreatedAt()  { return createdAt; }
}
