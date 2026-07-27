-- Phase 6.1 — SLA Engine
-- Part 1: track whether the one-time SLA_WARNING notification has already fired
--         for a ticket, so the 5-minute scheduler never sends duplicates.
ALTER TABLE tickets ADD COLUMN sla_warning_sent BOOLEAN DEFAULT FALSE;

-- Part 2: per-tenant working-hours schedule powering the business-hours-aware
--         SLA timer. One row per day of week. When this table is empty the SLA
--         timer falls back to running 24/7.
CREATE TABLE tenant_working_hours (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    day_of_week VARCHAR(3) NOT NULL CHECK (day_of_week IN ('MON','TUE','WED','THU','FRI','SAT','SUN')),
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    is_working_day BOOLEAN DEFAULT TRUE,
    UNIQUE (day_of_week)
);

-- Seed a default 5-day work week (Mon-Fri 09:00-18:00, weekend off).
INSERT INTO tenant_working_hours (id, day_of_week, start_time, end_time, is_working_day) VALUES
    (gen_random_uuid(), 'MON', '09:00:00', '18:00:00', TRUE),
    (gen_random_uuid(), 'TUE', '09:00:00', '18:00:00', TRUE),
    (gen_random_uuid(), 'WED', '09:00:00', '18:00:00', TRUE),
    (gen_random_uuid(), 'THU', '09:00:00', '18:00:00', TRUE),
    (gen_random_uuid(), 'FRI', '09:00:00', '18:00:00', TRUE),
    (gen_random_uuid(), 'SAT', '09:00:00', '18:00:00', FALSE),
    (gen_random_uuid(), 'SUN', '09:00:00', '18:00:00', FALSE);
