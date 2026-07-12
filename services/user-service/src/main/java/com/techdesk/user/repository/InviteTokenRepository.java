package com.techdesk.user.repository;

import com.techdesk.user.entity.InviteToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InviteTokenRepository extends JpaRepository<InviteToken, UUID> {
}
