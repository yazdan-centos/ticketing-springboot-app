-- Read-only. Run on a V6 snapshot before V7. One result per violation.
WITH catalogue(key) AS (VALUES
    ('dashboard.view'),
    ('tickets.view'),
    ('tickets.viewAll'),
    ('tickets.create'),
    ('tickets.edit'),
    ('tickets.delete'),
    ('tickets.assign'),
    ('tickets.changeStatus'),
    ('tickets.comment'),
    ('tickets.internalNotes'),
    ('users.view'),
    ('users.create'),
    ('users.edit'),
    ('users.delete'),
    ('customers.view'),
    ('customers.create'),
    ('customers.edit'),
    ('customers.delete'),
    ('contracts.view'),
    ('contracts.create'),
    ('contracts.edit'),
    ('contracts.delete'),
    ('categories.view'),
    ('categories.create'),
    ('categories.edit'),
    ('categories.delete'),
    ('permissions.view'),
    ('permissions.create'),
    ('permissions.edit'),
    ('permissions.delete'))
SELECT 'users.role' AS violation, id FROM users WHERE NOT (role IN ('ADMIN', 'MANAGER', 'EXPERT', 'CUSTOMER'))
UNION ALL
SELECT 'users.role_customer' AS violation, id FROM users WHERE NOT ((role = 'CUSTOMER') = (customer_id IS NOT NULL))
UNION ALL
SELECT 'contracts.date_range' AS violation, id FROM contracts WHERE NOT (end_date >= start_date)
UNION ALL
SELECT 'contracts.status' AS violation, id FROM contracts WHERE NOT (status IN ('ACTIVE', 'SUSPENDED', 'EXPIRED'))
UNION ALL
SELECT 'contracts.sla' AS violation, id FROM contracts WHERE NOT (sla IN ('BASIC', 'STANDARD', 'PREMIUM'))
UNION ALL
SELECT 'tickets.status' AS violation, id FROM tickets WHERE NOT (status IN ('OPEN', 'IN_PROGRESS', 'WAITING_CUSTOMER', 'RESOLVED', 'CLOSED'))
UNION ALL
SELECT 'tickets.priority' AS violation, id FROM tickets WHERE NOT (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT'))
UNION ALL
SELECT 'tickets.timestamp_order' AS violation, id FROM tickets WHERE NOT (updated_at >= created_at)
UNION ALL
SELECT 'ticket_comments.author_role' AS violation, id FROM ticket_comments WHERE NOT (author_role IN ('ADMIN', 'MANAGER', 'EXPERT', 'CUSTOMER'))
UNION ALL
SELECT 'comment_attachments.file_size' AS violation, id FROM comment_attachments WHERE NOT (file_size BETWEEN 0 AND 10485760)
UNION ALL
SELECT 'role_permissions.role' AS violation, id FROM role_permissions WHERE NOT (role IN ('ADMIN', 'MANAGER', 'EXPERT', 'CUSTOMER'))
UNION ALL
SELECT 'user_permission_overrides.type' AS violation, id FROM user_permission_overrides WHERE NOT (type IN ('GRANTED', 'REVOKED'))
UNION ALL
SELECT 'tickets.contract_customer' AS violation, id FROM tickets WHERE NOT (contract_id IS NULL OR EXISTS (SELECT 1 FROM contracts c WHERE c.id = tickets.contract_id AND c.customer_id = tickets.customer_id))
UNION ALL
SELECT 'role_permissions.permission_key' AS violation, id FROM role_permissions WHERE NOT (permission_key IN (SELECT key FROM catalogue))
UNION ALL
SELECT 'user_permission_overrides.permission_key' AS violation, id FROM user_permission_overrides WHERE NOT (permission_key IN (SELECT key FROM catalogue))
ORDER BY 1, 2;
