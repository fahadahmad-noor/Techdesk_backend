-- Phase 6.3: store old_value/new_value as TEXT rather than JSONB.
-- The audit HMAC is computed over the exact string persisted; jsonb normalizes whitespace on
-- read-back (e.g. {"a":1} -> {"a": 1}), which would make every signed row verify as tampered.
-- Audit values are only ever read back as opaque strings (never queried as JSON), so TEXT is the
-- correct, tamper-evident representation.

ALTER TABLE audit_logs ALTER COLUMN old_value TYPE text USING old_value::text;
ALTER TABLE audit_logs ALTER COLUMN new_value TYPE text USING new_value::text;
