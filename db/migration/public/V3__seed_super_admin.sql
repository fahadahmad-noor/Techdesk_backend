-- ============================================================
-- V3: Create the SUPER_ADMIN table
--
-- This is the platform owner account used by Adept Tech Solutions
-- to manage all tenants on the TechDesk platform.
--
-- The SUPER_ADMIN does NOT belong to any tenant schema.
-- They exist in the public schema's super_admins table.
-- ============================================================

CREATE TABLE IF NOT EXISTS super_admins (
    id            UUID PRIMARY KEY,
    email         VARCHAR(100) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    first_name    VARCHAR(50)  NOT NULL,
    last_name     VARCHAR(50)  NOT NULL,
    role          VARCHAR(30)  NOT NULL DEFAULT 'SUPER_ADMIN',
    status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
