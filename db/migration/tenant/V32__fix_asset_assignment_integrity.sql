-- V32: closes two asset-assignment data-integrity gaps.
--
-- 1. Optimistic locking: assets had no version column, so two concurrent
--    assign requests for the same asset could both succeed (last-writer-wins),
--    silently double-assigning a physical asset.
ALTER TABLE assets ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- 2. At most one OPEN assignment-history row per asset. Previously an admin
--    could PATCH an asset's status back to AVAILABLE without going through
--    the return flow, leaving assigned_to populated and the old history row
--    open; the next assignment then inserted a second open row for the same
--    asset, which later surfaced as IncorrectResultSizeDataAccessException.
CREATE UNIQUE INDEX idx_asset_hist_one_open_per_asset
    ON asset_assignment_history (asset_id)
    WHERE returned_at IS NULL;
