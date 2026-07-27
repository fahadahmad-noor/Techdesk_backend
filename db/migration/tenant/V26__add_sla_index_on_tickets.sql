-- Phase 6.1 — SLA Engine
-- Partial index that keeps the every-5-minute SLA warning/breach scan off a full
-- table scan on large ticket volumes. Covers exactly the columns the scheduler
-- filters on and only indexes rows that actually carry an SLA deadline.
--
-- NOTE: the plan called for CREATE INDEX CONCURRENTLY. Flyway wraps each migration
-- in a transaction and CONCURRENTLY cannot run inside one, and these tenant
-- migrations execute at schema-provisioning time against an empty tickets table,
-- so a plain (fully locking) CREATE INDEX takes no meaningful lock. Using the
-- transactional form keeps Flyway happy without any real-world locking cost.
CREATE INDEX IF NOT EXISTS idx_tickets_sla
    ON tickets (sla_due_at, is_sla_breached, status)
    WHERE sla_due_at IS NOT NULL;
