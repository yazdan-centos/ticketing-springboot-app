ALTER TABLE tickets ADD CONSTRAINT ck_tickets_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'WAITING_CUSTOMER', 'RESOLVED', 'CLOSED'));
ALTER TABLE tickets ADD CONSTRAINT ck_tickets_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT'));
ALTER TABLE tickets ADD CONSTRAINT ck_tickets_timestamp_order CHECK (updated_at >= created_at);
ALTER TABLE ticket_comments ADD CONSTRAINT ck_ticket_comments_author_role CHECK (author_role IN ('ADMIN', 'MANAGER', 'EXPERT', 'CUSTOMER'));
ALTER TABLE comment_attachments ADD CONSTRAINT ck_comment_attachments_file_size CHECK (file_size BETWEEN 0 AND 10485760);

ALTER TABLE tickets ADD CONSTRAINT fk_tickets_contract_customer
    FOREIGN KEY (contract_id, customer_id) REFERENCES contracts (id, customer_id);
ALTER TABLE tickets DROP CONSTRAINT fk_tickets_on_contract;
