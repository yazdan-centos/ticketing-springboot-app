CREATE TABLE pending_attachment_deletions (
    storage_key uuid PRIMARY KEY,
    attempts integer NOT NULL DEFAULT 0,
    next_attempt timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX pending_attachment_due ON pending_attachment_deletions(next_attempt) WHERE attempts < 5;

-- Queue in the deleting transaction, including cascades. Workers only see committed rows.
CREATE FUNCTION enqueue_attachment_deletion() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO pending_attachment_deletions(storage_key) VALUES (OLD.storage_key)
    ON CONFLICT DO NOTHING;
    RETURN OLD;
END;
$$;
CREATE TRIGGER queue_attachment AFTER DELETE ON comment_attachments
    FOR EACH ROW EXECUTE FUNCTION enqueue_attachment_deletion();
