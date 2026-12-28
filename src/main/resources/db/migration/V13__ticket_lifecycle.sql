-- Ticket lifecycle statuses are OPEN, UNASSIGNED, IN_PROGRESS, RESOLVED and CLOSED.
-- Waiting states move to the derived chat state and are no longer persisted as ticket status.
UPDATE tickets SET status = 'IN_PROGRESS' WHERE status = 'WAITING_CUSTOMER';

ALTER TABLE tickets ADD COLUMN resolved_at TIMESTAMP(6) WITHOUT TIME ZONE;

UPDATE tickets SET resolved_at = COALESCE(updated_at, created_at)
WHERE status = 'RESOLVED' AND resolved_at IS NULL;

ALTER TABLE tickets DROP CONSTRAINT ck_tickets_status;
ALTER TABLE tickets ADD CONSTRAINT ck_tickets_status
    CHECK (status IN ('OPEN', 'UNASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'));

CREATE INDEX tickets_resolved_at_idx ON tickets(resolved_at) WHERE status = 'RESOLVED';
