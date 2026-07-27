-- V23: add type column to notifications (Phase 5.4)
-- Supports categorised in-app notifications so the UI can render the right icon per event.
ALTER TABLE notifications ADD COLUMN type VARCHAR(50) DEFAULT 'GENERAL' NOT NULL;
