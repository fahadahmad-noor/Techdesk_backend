-- V13: seed 6 system roles and ~25 permissions, then wire them together

-- Roles
INSERT INTO roles (id, name, description) VALUES
    ('00000000-0000-0000-0000-000000000001', 'SUPER_ADMIN',    'Platform-level administrator'),
    ('00000000-0000-0000-0000-000000000002', 'COMPANY_ADMIN',  'Tenant company administrator'),
    ('00000000-0000-0000-0000-000000000003', 'IT_MANAGER',     'IT department manager'),
    ('00000000-0000-0000-0000-000000000004', 'IT_STAFF',       'IT support staff'),
    ('00000000-0000-0000-0000-000000000005', 'EMPLOYEE',       'Regular company employee'),
    ('00000000-0000-0000-0000-000000000006', 'AUDITOR',        'Read-only auditor');

-- Permissions
INSERT INTO permissions (id, code, description) VALUES
    ('10000000-0000-0000-0000-000000000001', 'TICKET_CREATE',          'Create a new ticket'),
    ('10000000-0000-0000-0000-000000000002', 'TICKET_VIEW_OWN',        'View own tickets'),
    ('10000000-0000-0000-0000-000000000003', 'TICKET_VIEW_ALL',        'View all tickets in tenant'),
    ('10000000-0000-0000-0000-000000000004', 'TICKET_UPDATE_STATUS',   'Change ticket status'),
    ('10000000-0000-0000-0000-000000000005', 'TICKET_REASSIGN',        'Reassign ticket to another agent'),
    ('10000000-0000-0000-0000-000000000006', 'TICKET_COMMENT',         'Add comment to a ticket'),
    ('10000000-0000-0000-0000-000000000007', 'TICKET_COMMENT_INTERNAL','Add internal-only comment'),
    ('10000000-0000-0000-0000-000000000008', 'USER_CREATE',            'Create a new user'),
    ('10000000-0000-0000-0000-000000000009', 'USER_VIEW',              'View user profiles'),
    ('10000000-0000-0000-0000-000000000010', 'USER_UPDATE',            'Update user profile'),
    ('10000000-0000-0000-0000-000000000011', 'USER_INVITE',            'Invite a user via email'),
    ('10000000-0000-0000-0000-000000000012', 'USER_DEACTIVATE',        'Deactivate a user account'),
    ('10000000-0000-0000-0000-000000000013', 'DEPARTMENT_MANAGE',      'Create and update departments'),
    ('10000000-0000-0000-0000-000000000014', 'ROLE_MANAGE',            'Modify role-permission mappings'),
    ('10000000-0000-0000-0000-000000000015', 'ASSET_CREATE',           'Register a new asset'),
    ('10000000-0000-0000-0000-000000000016', 'ASSET_ASSIGN',           'Assign asset to a user'),
    ('10000000-0000-0000-0000-000000000017', 'ASSET_VIEW',             'View asset inventory'),
    ('10000000-0000-0000-0000-000000000018', 'GADGET_REQUEST',         'Submit a gadget request'),
    ('10000000-0000-0000-0000-000000000019', 'GADGET_APPROVE',         'Approve or reject gadget requests'),
    ('10000000-0000-0000-0000-000000000020', 'REPORT_VIEW',            'View reports and analytics'),
    ('10000000-0000-0000-0000-000000000021', 'AUDIT_VIEW',             'View audit log entries'),
    ('10000000-0000-0000-0000-000000000022', 'SLA_MANAGE',             'Configure SLA policies'),
    ('10000000-0000-0000-0000-000000000023', 'CATEGORY_MANAGE',        'Create and update ticket categories'),
    ('10000000-0000-0000-0000-000000000024', 'PRIORITY_RULE_MANAGE',   'Create and update priority rules'),
    ('10000000-0000-0000-0000-000000000025', 'NOTIFICATION_VIEW',      'View own notifications');

-- SUPER_ADMIN: all permissions
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000001', id FROM permissions;

-- COMPANY_ADMIN: everything except audit
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000002', id FROM permissions
WHERE code NOT IN ('AUDIT_VIEW');

-- IT_MANAGER: tickets (all), users (view), assets, reports, categories, sla
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000003', id FROM permissions
WHERE code IN ('TICKET_CREATE','TICKET_VIEW_ALL','TICKET_UPDATE_STATUS','TICKET_REASSIGN',
               'TICKET_COMMENT','TICKET_COMMENT_INTERNAL','USER_VIEW','ASSET_VIEW','ASSET_ASSIGN',
               'REPORT_VIEW','CATEGORY_MANAGE','PRIORITY_RULE_MANAGE','SLA_MANAGE','NOTIFICATION_VIEW');

-- IT_STAFF: work on tickets, view own, internal comments, asset view
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000004', id FROM permissions
WHERE code IN ('TICKET_CREATE','TICKET_VIEW_ALL','TICKET_UPDATE_STATUS',
               'TICKET_COMMENT','TICKET_COMMENT_INTERNAL','ASSET_VIEW','NOTIFICATION_VIEW');

-- EMPLOYEE: create + view own tickets, comment, gadget request
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000005', id FROM permissions
WHERE code IN ('TICKET_CREATE','TICKET_VIEW_OWN','TICKET_COMMENT',
               'GADGET_REQUEST','NOTIFICATION_VIEW');

-- AUDITOR: read-only — audit log and reports only
INSERT INTO role_permissions (role_id, permission_id)
SELECT '00000000-0000-0000-0000-000000000006', id FROM permissions
WHERE code IN ('AUDIT_VIEW','REPORT_VIEW','TICKET_VIEW_ALL','USER_VIEW','ASSET_VIEW');
