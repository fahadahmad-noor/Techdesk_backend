-- V15: Row-Level Security on tickets table
-- EMPLOYEE sees only their own reported tickets
-- IT_STAFF sees only tickets assigned to them
-- IT_MANAGER / COMPANY_ADMIN / SUPER_ADMIN see all rows in tenant schema

ALTER TABLE tickets ENABLE ROW LEVEL SECURITY;
ALTER TABLE tickets FORCE ROW LEVEL SECURITY;

CREATE POLICY ticket_visibility_policy ON tickets
    FOR ALL
    TO PUBLIC
    USING (
        -- Managers and admins always have full access
        current_setting('app.current_user_role', true) IN ('IT_MANAGER', 'COMPANY_ADMIN', 'SUPER_ADMIN', 'AUDITOR')
        -- IT_STAFF sees tickets assigned to them OR open/unassigned
        OR (
            current_setting('app.current_user_role', true) = 'IT_STAFF'
            AND (
                assigned_to = NULLIF(current_setting('app.current_user_id', true), '')::uuid
                OR status IN ('OPEN', 'AUTO_ASSIGNED')
            )
        )
        -- EMPLOYEE sees only their own reported tickets
        OR reporter_id = NULLIF(current_setting('app.current_user_id', true), '')::uuid
    );
