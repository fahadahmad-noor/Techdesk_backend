-- Phase 6.2 — Reporting (async generation challenge task)
-- Backs the 202-Accepted / poll / download flow for reports that take longer than the
-- synchronous cutover. One row per async report request, isolated per tenant schema.
CREATE TABLE report_jobs (
    id UUID PRIMARY KEY,
    report_type   VARCHAR(50) NOT NULL,
    params_json   TEXT,
    status        VARCHAR(20) NOT NULL CHECK (status IN ('RUNNING', 'READY', 'FAILED')),
    result_json   TEXT,
    error_message TEXT,
    requested_by  UUID,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    completed_at  TIMESTAMP
);

CREATE INDEX idx_report_jobs_status ON report_jobs (status);
