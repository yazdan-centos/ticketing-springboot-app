ALTER TABLE ticket_comments ADD COLUMN author_name VARCHAR(100);
ALTER TABLE ticket_comments ADD COLUMN author_role VARCHAR(20);
UPDATE ticket_comments c SET author_name = u.full_name, author_role = u.role FROM users u WHERE c.author_id = u.id;
ALTER TABLE ticket_comments ALTER COLUMN author_name SET NOT NULL;
ALTER TABLE ticket_comments ALTER COLUMN author_role SET NOT NULL;
CREATE UNIQUE INDEX users_username_folded ON users (lower(username));
CREATE UNIQUE INDEX contracts_code_folded ON contracts (lower(code));
