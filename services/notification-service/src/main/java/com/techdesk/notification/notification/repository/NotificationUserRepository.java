package com.techdesk.notification.notification.repository;

import com.techdesk.notification.notification.entity.NotificationUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationUserRepository extends JpaRepository<NotificationUser, UUID> {

    /** Broadcast recipients: every active user holding the given role in this tenant. */
    List<NotificationUser> findByRoleAndStatus(String role, String status);
}
