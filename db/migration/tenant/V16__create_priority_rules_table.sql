-- V16: Priority rules table for the weighted priority engine
-- keywords stored as comma-separated VARCHAR — no extra Hibernate lib, H2-compatible for tests
-- reporter_dept NULL means "match any department" (wildcard)
-- weight drives the weighted-sum scoring — higher = more influence

CREATE TABLE priority_rules (
    id              UUID PRIMARY KEY,
    category_id     UUID NOT NULL REFERENCES ticket_categories(id) ON DELETE CASCADE,
    keywords        VARCHAR(1000),
    reporter_dept   VARCHAR(100),
    result_priority VARCHAR(20) NOT NULL CHECK (result_priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    weight          INT NOT NULL DEFAULT 10,
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_priority_rules_category ON priority_rules(category_id);
CREATE INDEX idx_priority_rules_active   ON priority_rules(is_active);
