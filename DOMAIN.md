# Ticketing domain

A ticket belongs to one customer and one category. It always has a creator, can have an assignee and a contract, and can accumulate comments. Users receive permissions from their role and may have individual overrides.

## Relationships and cardinality

Read each line from parent to child. A parent can have zero or more children. At the parent end, `||` means each child requires exactly one parent and `|o` means each child accepts zero or one.

```mermaid
erDiagram
    customers ||--o{ contracts : customer_id
    customers |o--o{ users : customer_id
    customers ||--o{ tickets : customer_id
    categories ||--o{ tickets : category_id
    contracts |o--o{ tickets : contract_id
    users ||--o{ tickets : created_by_id
    users |o--o{ tickets : assignee_id
    tickets ||--o{ ticket_comments : ticket_id
    users ||--o{ ticket_comments : author_id
    users ||--o{ user_permission_overrides : user_id
    revinfo ||--o{ revchanges : rev
```

`role_permissions` associates a role with its default permission keys. Users share defaults through the value in `users.role`. Roles and permission keys are application-defined values, so this association has no foreign key.

## Database constraints

Each of the eight application tables below has a generated `BIGINT` primary key named `id`. Numbers in parentheses give the maximum stored character count. Foreign-key columns follow the cardinalities above. The schema comes from [V1](src/main/resources/db/migration/V1__flyway_init_migrations.sql) and [V2](src/main/resources/db/migration/V2__comment_authors_and_lookup_keys.sql).

| Entity and table | Required columns besides ID | Nullable columns | Unique keys besides ID |
|---|---|---|---|
| Category · `categories` | name(100), active | description (text) | name |
| Customer · `customers` | name(200), contact_name(100), phone(20), email(100), active, created_at | address (text) | — |
| Contract · `contracts` | code(50), title(200), customer_id, start_date, end_date, sla(20), status(20), created_at | — | code and lower(code) |
| User · `users` | username(50), full_name(100), email(100), role(20), active, password(255), created_at | phone(20), customer_id | username, lower(username), email |
| Ticket · `tickets` | code(20), title(200), description (text), status(30), priority(20), category_id, customer_id, created_by_id, created_at, updated_at | contract_id, assignee_id | code |
| TicketComment · `ticket_comments` | ticket_id, author_id, author_name(100), author_role(20), body (text), internal, created_at | — | — |
| RolePermission · `role_permissions` | role(20), permission_key(50) | — | (role, permission_key) |
| UserPermissionOverride · `user_permission_overrides` | user_id, permission_key(50), type(10) | — | (user_id, permission_key), across both override types |

Two additional tables hold revision metadata. `revinfo.rev` is the primary key and `revtstmp` is nullable. Each `revchanges` row requires an existing revision and accepts a nullable `entityname` of up to 255 characters. V1 declares no primary key on `revchanges`.

## Validating creates and updates

Apply checks to the values that will actually be persisted. The mappers strip surrounding whitespace and convert blank values to null on mapped text fields. Request limits can be stricter than column widths. Imports and other writers that bypass controllers must supply required flags, timestamps, references and enum values themselves.

| Write path | Validation |
|---|---|
| Category | Require a nonblank name up to 80 characters. Limit description to 300. Check the trimmed name for an exact duplicate. |
| Customer | Require name (up to 120), contact name (100), a valid email and a phone. Limit address to 300. The service normalizes phone digits and accepts an Iranian mobile or landline. |
| User | Require a username matching `[A-Za-z0-9_.-]{3,40}`, a nonblank full name up to 100 and a valid email. A supplied phone must be a valid mobile. A CUSTOMER requires an existing customer ID. The service clears that association for other roles. Creation and password changes require at least six characters. Persist the encoded password. |
| Contract | Require a nonblank code up to 40 and title up to 150, an existing customer, both dates, a valid SLA and status. End date may equal or follow start date. |
| Ticket | Require a nonblank title up to 150, description up to 4,000, valid priority, existing category and effective customer. The caller's customer ID takes precedence when present. A selected contract must belong to that customer. A selected assignee must be an active, non-customer user. Take the creator from the authenticated caller. On insert, both the temporary code and the final ID-derived code must fit 20 characters and be unique. |
| Ticket comment | Require an existing ticket and authenticated author, nonblank body up to 4,000, internal flag and creation time. Write the author's name and role snapshots with the author ID. Internal comments also require the internal-notes permission. |
| Role defaults and user overrides | Accept defined roles and permission keys. Use the persisted authority string for each key. Deduplicate keys and store at most one override per user and key. The service stores grants outside the role defaults and revocations within them, and protects the administrator's permission to manage permissions. |

User and customer requests enforce email syntax and the 100-character column limit before persistence. [CustomerRequest](src/main/java/org/mapnaom/ticketingspringbootapp/dto/customer/CustomerRequest.java) · [UserRequest](src/main/java/org/mapnaom/ticketingspringbootapp/dto/user/UserRequest.java)

For duplicate checks, compare usernames and contract codes using the database's `lower(...)` semantics. Compare category names, user emails and ticket codes using their stored values. Customer emails have no uniqueness constraint. On update, exclude the row being edited. These checks can provide early field errors. The unique indexes still decide concurrent writes.

Validate foreign-key IDs by resolving the referenced row in the write transaction. A positive ID alone cannot establish existence. Contract ownership, assignee eligibility, date order and legal ticket status transitions are service rules. The migrations contain no SQL checks for them. Changing a contract's customer can also invalidate the ownership rule for existing tickets, so the contract service rejects reassignment while tickets reference it. Ticket writes and contract updates lock the contract row when validating this relationship.

## Deletes and concurrent writes

The foreign keys use PostgreSQL's default delete behavior. Check incoming references before deleting a parent. A nullable foreign key still blocks a delete while a child points to that parent.

| Delete target | References to inspect |
|---|---|
| Customer | Contracts, users linked to the customer, and tickets. |
| Category or contract | Tickets using that category or contract. |
| User | Tickets created by or assigned to the user, authored comments and permission overrides. The user service also rejects self-deletion. |
| Ticket | Comments belonging to the ticket. |
| Revision | Change rows belonging to the revision. |

JPA cascades removal from a ticket to its comments and from a user to its permission overrides. Direct SQL deletes must handle these children explicitly. Comment snapshots preserve display information while the author foreign key continues to protect the user row. Permission replacement uses a transaction and a lock, deletes existing rows, and flushes before inserting replacements to avoid temporarily duplicating a composite key. [Entity mappings](src/main/java/org/mapnaom/ticketingspringbootapp/entity) · [PermissionServiceImpl](src/main/java/org/mapnaom/ticketingspringbootapp/service/impl/PermissionServiceImpl.java)

Another transaction can insert a duplicate or change a reference after a precheck. Keep write operations transactional and allow a failed flush or commit to roll back. The API maps `DataIntegrityViolationException` to HTTP 409 and includes a field for recognized username, user email, category name and contract code conflicts. Other integrity conflicts receive a generic 409. [ApiExceptionHandler](src/main/java/org/mapnaom/ticketingspringbootapp/controller/ApiExceptionHandler.java)
