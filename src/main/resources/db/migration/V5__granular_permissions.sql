CREATE TEMP TABLE permission_expansion ON COMMIT DROP AS
SELECT module || '.manage' AS legacy, module || '.' || action AS authority
FROM unnest(ARRAY['users','customers','contracts','categories','permissions']) AS modules(module)
CROSS JOIN unnest(ARRAY['view','create','edit','delete']) AS actions(action)
WHERE action <> 'view' OR module = 'permissions';

INSERT INTO role_permissions (role, permission_key)
SELECT r.role, e.authority
FROM role_permissions r JOIN permission_expansion e ON r.permission_key = e.legacy
ON CONFLICT DO NOTHING;

-- Revocation wins if existing granular and legacy overrides disagree.
INSERT INTO user_permission_overrides (user_id, permission_key, type)
SELECT u.user_id, e.authority, u.type
FROM user_permission_overrides u JOIN permission_expansion e ON u.permission_key = e.legacy
ON CONFLICT (user_id, permission_key) DO UPDATE SET type = 'REVOKED'
WHERE excluded.type = 'REVOKED';

DELETE FROM role_permissions WHERE permission_key IN (SELECT legacy FROM permission_expansion);
DELETE FROM user_permission_overrides WHERE permission_key IN (SELECT legacy FROM permission_expansion);

DELETE FROM user_permission_overrides o USING users u
WHERE o.user_id = u.id AND u.role = 'ADMIN' AND o.type = 'REVOKED'
  AND o.permission_key IN ('permissions.view','permissions.create','permissions.edit','permissions.delete');

-- Leave fresh databases empty for the configurable development initializer.
INSERT INTO role_permissions (role, permission_key)
SELECT 'ADMIN', authority FROM unnest(ARRAY[
    'dashboard.view', 'tickets.view', 'tickets.viewAll', 'tickets.create',
    'tickets.edit', 'tickets.delete', 'tickets.assign', 'tickets.changeStatus',
    'tickets.comment', 'tickets.internalNotes', 'users.view', 'users.create',
    'users.edit', 'users.delete', 'customers.view', 'customers.create',
    'customers.edit', 'customers.delete', 'contracts.view', 'contracts.create',
    'contracts.edit', 'contracts.delete', 'categories.view', 'categories.create',
    'categories.edit', 'categories.delete', 'permissions.view', 'permissions.create',
    'permissions.edit', 'permissions.delete'
]) AS catalogue(authority)
WHERE EXISTS (SELECT 1 FROM role_permissions) OR EXISTS (SELECT 1 FROM users)
ON CONFLICT DO NOTHING;
