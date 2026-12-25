ALTER TABLE users ADD CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'MANAGER', 'EXPERT', 'CUSTOMER'));
ALTER TABLE users ADD CONSTRAINT ck_users_role_customer CHECK ((role = 'CUSTOMER') = (customer_id IS NOT NULL));
