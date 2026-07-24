-- V31: tenant-configurable asset categories.
-- Categories were previously a fixed 8-value CHECK constraint on assets.category;
-- each tenant can now manage its own category list via asset-service.
CREATE TABLE asset_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(50) UNIQUE NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO asset_categories (name) VALUES
    ('LAPTOP'), ('MONITOR'), ('KEYBOARD'), ('MOUSE'),
    ('HEADPHONES'), ('PRINTER'), ('ROUTER'), ('OTHER');

-- Category is now validated against asset_categories at the application layer
-- so tenants can add their own; drop the hardcoded CHECK constraint.
ALTER TABLE assets DROP CONSTRAINT IF EXISTS assets_category_check;
