-- V22: Link gadget requests to reserved/assigned assets (Phase 5.2).
-- asset_id is populated when the approval workflow reserves an asset from asset-service.
-- updated_at tracks the last state transition for optimistic concurrency and timeline display.
ALTER TABLE gadget_requests ADD COLUMN asset_id UUID
    REFERENCES assets(id) ON DELETE SET NULL;

ALTER TABLE gadget_requests ADD COLUMN updated_at TIMESTAMP
    DEFAULT CURRENT_TIMESTAMP;
