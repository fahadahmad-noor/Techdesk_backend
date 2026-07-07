-- V14: add role_id FK to users, backfill from existing VARCHAR role column
ALTER TABLE users ADD COLUMN role_id UUID REFERENCES roles(id);

UPDATE users SET role_id = (
    SELECT id FROM roles WHERE name = users.role
);

-- role_id is now the source of truth — make it NOT NULL after backfill
ALTER TABLE users ALTER COLUMN role_id SET NOT NULL;

CREATE INDEX idx_users_role_id ON users(role_id);
CREATE INDEX idx_users_department_id ON users(department_id);
