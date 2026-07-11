-- V12: roles and permissions tables for triple-layer RBAC
CREATE TABLE roles (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(50) UNIQUE NOT NULL,
    description VARCHAR(255),
    is_system   BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE permissions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(80) UNIQUE NOT NULL,
    description VARCHAR(255),
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE role_permissions (
    role_id       UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id UUID NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

-- Per-user overrides: is_granted=false means explicit deny even if role allows
CREATE TABLE user_permissions (
    user_id       UUID    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    permission_id UUID    NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    is_granted    BOOLEAN NOT NULL DEFAULT TRUE,
    granted_by    UUID    REFERENCES users(id),
    granted_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, permission_id)
);
