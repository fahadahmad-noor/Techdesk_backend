-- V20: soft-delete support for assets (Phase 5.1)
-- deleted_at is administrative removal — distinct from the business RETIRED status.
-- A RETIRED asset stays visible in history/reports; a soft-deleted one is excluded
-- from all default listings and lookups.
ALTER TABLE assets ADD COLUMN deleted_at TIMESTAMP;

CREATE INDEX idx_assets_deleted_at ON assets(deleted_at);
