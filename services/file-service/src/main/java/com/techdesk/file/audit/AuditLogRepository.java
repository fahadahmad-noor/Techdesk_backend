package com.techdesk.file.audit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

// Repository for writing audit entries to the public schema.
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {}
