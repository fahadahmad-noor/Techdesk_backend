package com.techdesk.sla.tenant;

/** Minimal view of an active tenant used to drive schema-scoped scheduled jobs. */
public record TenantInfo(String tenantId, String schemaName) {}
