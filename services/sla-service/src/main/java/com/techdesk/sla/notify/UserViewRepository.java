package com.techdesk.sla.notify;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

// Schema-routed lookups for notification recipients.
public interface UserViewRepository extends JpaRepository<UserView, UUID> {

    List<UserView> findByRole(String role);
}
