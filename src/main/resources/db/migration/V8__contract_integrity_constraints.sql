ALTER TABLE contracts ADD CONSTRAINT ck_contracts_date_range CHECK (end_date >= start_date);
ALTER TABLE contracts ADD CONSTRAINT ck_contracts_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'EXPIRED'));
ALTER TABLE contracts ADD CONSTRAINT ck_contracts_sla CHECK (sla IN ('BASIC', 'STANDARD', 'PREMIUM'));
ALTER TABLE contracts ADD CONSTRAINT uk_contracts_id_customer UNIQUE (id, customer_id);
