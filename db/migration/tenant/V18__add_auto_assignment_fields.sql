-- V18: fields required by the IT staff auto-assignment scoring engine
-- is_available / location support availabilityScore and locationMatch;
-- required_skill lets a category be matched against a staff member's staff_skills tags.

ALTER TABLE users ADD COLUMN is_available BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE users ADD COLUMN location VARCHAR(100);

ALTER TABLE ticket_categories ADD COLUMN required_skill VARCHAR(50);
