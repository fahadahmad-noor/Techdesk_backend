-- V21: Configurable per-gadget-type approval gate (Phase 5.2).
-- When requires_manager_approval = TRUE, a gadget request of that type enters
-- PENDING_MANAGER_APPROVAL and waits for an IT Manager decision.
-- When FALSE, the request skips approval and proceeds directly to asset availability.
CREATE TABLE gadget_type_approval_rules (
    id              UUID         PRIMARY KEY,
    gadget_type     VARCHAR(50)  UNIQUE NOT NULL,
    requires_manager_approval BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
);

-- Seed rows aligned with the roadmap scenario (Sana's Company Admin configuration):
--   High-value / network-impacting items require IT Manager sign-off.
--   Low-value peripherals are auto-approved to reduce workflow friction.
INSERT INTO gadget_type_approval_rules (id, gadget_type, requires_manager_approval) VALUES
    (gen_random_uuid(), 'LAPTOP',     TRUE),
    (gen_random_uuid(), 'MONITOR',    FALSE),
    (gen_random_uuid(), 'KEYBOARD',   FALSE),
    (gen_random_uuid(), 'MOUSE',      FALSE),
    (gen_random_uuid(), 'HEADPHONES', FALSE),
    (gen_random_uuid(), 'PRINTER',    TRUE),
    (gen_random_uuid(), 'ROUTER',     TRUE),
    (gen_random_uuid(), 'OTHER',      TRUE);
