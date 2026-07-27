-- Phase 6.3: enforce audit-log immutability at the database layer.
-- audit_logs is insert-only; any UPDATE or DELETE is rejected regardless of the caller's role,
-- so a compromised service account still cannot rewrite history. Break-glass for ops: a superuser
-- may ALTER TABLE audit_logs DISABLE TRIGGER trg_audit_logs_immutable for deliberate maintenance.

CREATE OR REPLACE FUNCTION prevent_audit_log_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'audit_logs is immutable: % is not permitted', TG_OP;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_audit_logs_immutable ON audit_logs;
CREATE TRIGGER trg_audit_logs_immutable
    BEFORE UPDATE OR DELETE ON audit_logs
    FOR EACH ROW EXECUTE FUNCTION prevent_audit_log_mutation();

-- Composite index backing the read API's common filter (tenant + entity type, newest first).
CREATE INDEX IF NOT EXISTS idx_audit_logs_query
    ON audit_logs (tenant_id, entity_type, timestamp DESC);
