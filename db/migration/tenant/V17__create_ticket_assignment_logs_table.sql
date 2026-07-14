-- V17: Ticket assignment & status-change audit log
-- Every ticket creation, assignment, status transition, and reassignment is recorded here.
-- reason_json stores a structured breakdown (e.g. scoring detail for auto-assignment).

CREATE TABLE ticket_assignment_logs (
    id          UUID PRIMARY KEY,
    ticket_id   UUID NOT NULL REFERENCES tickets(id) ON DELETE CASCADE,
    assigned_to UUID REFERENCES users(id) ON DELETE SET NULL,
    assigned_by UUID REFERENCES users(id) ON DELETE SET NULL,
    action      VARCHAR(50) NOT NULL
        CHECK (action IN ('CREATED', 'ASSIGNED', 'STATUS_CHANGED', 'REASSIGNED', 'COMMENT_ADDED')),
    reason_json TEXT,          -- JSON stored as TEXT — no JSONB in H2, safe for all envs
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_tal_ticket    ON ticket_assignment_logs(ticket_id);
CREATE INDEX idx_tal_action    ON ticket_assignment_logs(action);
CREATE INDEX idx_tal_created   ON ticket_assignment_logs(created_at);
