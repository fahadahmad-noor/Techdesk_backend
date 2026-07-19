-- V30: forced password change on first login.
-- Set true when an account is provisioned with a temporary password (tenant admin
-- seeding); cleared by auth-service's /api/auth/change-password.
ALTER TABLE users ADD COLUMN IF NOT EXISTS must_change_password BOOLEAN NOT NULL DEFAULT false;
