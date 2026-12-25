ALTER TABLE role_permissions ADD CONSTRAINT ck_role_permissions_role CHECK (role IN ('ADMIN', 'MANAGER', 'EXPERT', 'CUSTOMER'));
ALTER TABLE user_permission_overrides ADD CONSTRAINT ck_user_permission_overrides_type CHECK (type IN ('GRANTED', 'REVOKED'));

CREATE TABLE permission_catalogue (permission_key varchar(50) PRIMARY KEY);
INSERT INTO permission_catalogue (permission_key) VALUES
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
    ('permissions.delete');

ALTER TABLE role_permissions ADD CONSTRAINT fk_role_permission_key
    FOREIGN KEY (permission_key) REFERENCES permission_catalogue;
ALTER TABLE user_permission_overrides ADD CONSTRAINT fk_override_permission_key
    FOREIGN KEY (permission_key) REFERENCES permission_catalogue;
