-- Phase 6.2 — Reporting
-- Tickets carry no resolution or first-response timestamp; updated_at moves on every
-- edit and can't measure resolution time or response-SLA compliance. Add dedicated,
-- set-once columns that ticket-service stamps on the relevant status transitions.
ALTER TABLE tickets ADD COLUMN resolved_at TIMESTAMP;
ALTER TABLE tickets ADD COLUMN first_response_at TIMESTAMP;

-- Reporting reads filter/aggregate heavily on these; index the resolution timeline.
CREATE INDEX idx_tickets_resolved_at ON tickets (resolved_at) WHERE resolved_at IS NOT NULL;
CREATE INDEX idx_tickets_created_at ON tickets (created_at);

-- Best-effort backfill so historical reports aren't blank for already-resolved tickets.
-- updated_at is an approximation for rows that predate this column; new rows get an
-- accurate resolved_at from ticket-service.
UPDATE tickets SET resolved_at = updated_at
    WHERE status IN ('RESOLVED', 'CLOSED') AND resolved_at IS NULL;
