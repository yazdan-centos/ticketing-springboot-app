# Ticketing API

## Deploy on AlmaLinux 10

Use the [standalone deployment script](deploy-almalinux10.sh) for the Spring Boot API and React client on a fresh, dedicated server. See the [installation and upgrade guide](docs/deployment.md) for private GitHub access, HTTPS, the initial administrator and backups.

## Local configuration

Set `SPRING_PROFILES_ACTIVE=dev` and edit `src/main/resources/application-dev.properties` to enable or disable each group of sample records. Restart the application to apply changes. Each group only fills an empty table and skips missing or ambiguous dependencies. Disabling a group preserves existing rows. Set `TICKETING_SEED_ENABLED=false` to skip all groups. The initializer stays disabled when `dev` is absent or `prod` is active.

Use Java 17 and a PostgreSQL database. Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` for the application. The database user needs permission to run Flyway migrations.

Set `TICKETING_JWT_SECRET` to a Base64-encoded random key of at least 32 bytes. Keep the same secret across instances. For a local PowerShell session, generate one with:

```powershell
$env:TICKETING_JWT_SECRET = node -p "require('crypto').randomBytes(32).toString('base64')"
.\mvnw.cmd spring-boot:run
```

Set `VITE_USE_MOCK=false` and `VITE_API_BASE_URL=http://localhost:8089/api` in the React client. The default allowed frontend origin is `http://localhost:5173`. Override it with `TICKETING_FRONTEND_ORIGIN`.

Ticket lifecycle: persisted statuses are `OPEN`, `UNASSIGNED`, `IN_PROGRESS`, `RESOLVED` and `CLOSED`. Chat waiting states (`WAITING_CUSTOMER`, `WAITING_SUPPORT`) are derived from the latest public comment and exposed as `chatWaitingState`; they never change the ticket status. `RESOLVED` tickets are closed automatically by the scheduler after `ticketing.ticket.auto-close-days` (default 7, env `TICKETING_TICKET_AUTO_CLOSE_DAYS`). The scheduler check interval is `ticketing.ticket.auto-close-check-ms` (default 60000). `CLOSED` tickets reject every write operation.


## Real-time ticket reply notifications

Connect to `/api/ws` using STOMP over WebSocket and send `Authorization: Bearer <token>` in the STOMP `CONNECT` frame. All authenticated roles may subscribe only to `/user/queue/ticket-replies`. The server rejects other destinations and all client `SEND` frames. WebSocket origins reuse `ticketing.cors.allowed-origins`, and the Nginx template must forward the `Upgrade` and `Connection` headers for `/api/`.

- A public reply from an `ADMIN`, `MANAGER` or `EXPERT` goes only to active `CUSTOMER` users in the ticket's customer organisation.
- A public `CUSTOMER` reply goes to the assigned active `EXPERT`, if any. Active `MANAGER` and `ADMIN` users also receive it when the ticket is unassigned or its priority is `HIGH` or `URGENT`. A `LOW` or `MEDIUM` ticket assigned to a manager or admin produces no staff notification.
- Staff need effective `tickets.view` and visibility through `tickets.viewAll`, ticket creation, assignment or membership in the ticket's customer organisation. Role defaults and individual grants and revocations apply.
- Delivery happens after commit, once per recipient ID, excluding the author. Internal notes, rolled-back replies and opening attachment comments from multipart ticket creation produce no notifications. A delivery failure leaves the HTTP response and other recipients unaffected. Notifications are never persisted.

The [notification payload](docs/API_CONTRACT.md#real-time-ticket-reply-notifications) includes the event ID, ticket ID, code and title, timestamp, author role, priority and `assigneeId` (explicitly `null` when unassigned). It excludes comment bodies, author names, internal notes and customer information.

## Server file storage

Put [storage.xml](storage.xml) in the server process's working directory, or set `TICKETING_STORAGE_CONFIG` to the XML file's absolute path. Edit the file and restart the service to apply changes without rebuilding the JAR.

```xml
<storage>
    <root>D:/ticketing-data</root>
</storage>
```

The application creates `ticket-attachments` and `contract-scans` under this root when writing files. Relative roots resolve beside the XML. A missing file or empty root defaults to `./uploads` under the working directory. Malformed XML fails startup. An existing `CONTRACT_SCAN_DIR` setting overrides the scan directory only.

Use persistent storage writable by the service account, outside any public web directory. All server instances must share the same files. Before upgrading, back up PostgreSQL and the existing scans. Flyway V6 exports existing ticket attachment bytes to disk and removes the binary column. Allow enough disk space and downtime for the export. An interrupted migration can leave unreferenced files.

Back up the files and database together. To change the root later, stop the service and copy both subdirectories to the new root before restarting. Changing the XML alone does not move files.

## First administrator

After V12, use a privileged session on an empty installation. Generate a raw BCrypt hash locally with Spring Security's `new BCryptPasswordEncoder().encode(password)` using a password of at least six characters and at most 72 UTF-8 bytes. Do not include a `{bcrypt}` prefix. In psql run the following once. This grants the initial ADMIN role all 30 permissions. Review existing role defaults separately on populated installations.

```sql
\prompt 'Admin username: ' admin_name
\prompt 'Admin email: ' admin_email
\prompt 'Raw BCrypt hash: ' password_hash
BEGIN;
INSERT INTO users (username, full_name, email, password, role, active, customer_id, created_at)
VALUES (:'admin_name', :'admin_name', :'admin_email', :'password_hash', 'ADMIN', true, NULL, now());
INSERT INTO role_permissions(role, permission_key)
SELECT 'ADMIN', permission_key FROM permission_catalogue ON CONFLICT DO NOTHING;
COMMIT;
```

## Integrity upgrade and recovery

1. Stop writers and back up the database and storage together. Rehearse on an isolated copy with its own storage. For earlier schemas, target V6 first. Keep V1–V6 unchanged.
2. Run [integrity-preflight.sql](docs/integrity-preflight.sql) on V6. Save every violation and row ID. Resolve ownership from authoritative customer and contract records. Reconstruct timestamps and dates from history, map obsolete enums and grants only with owner approval, and check attachment sizes against original files. Review each correction, preserve originals and rerun until the report is empty. The migrations reject invalid rows without rewriting them.
3. Deploy the backend and matching version-aware client together. Apply V7–V12 once. Check Hibernate validation, login, a versioned edit and attachment downloads. Restore the coordinated backup if the rollout must be reversed.
4. Start one instance with `--app.attachment-reconciliation=report` and sample seeding disabled. Review logs for missing, unreadable, mismatched and orphaned attachments. Restore damaged files from backup. Only after confirming the database and storage root match, use `--app.attachment-reconciliation=queue` to queue unreferenced UUID files, including interrupted V6 exports. Default mode is `off`. Neither mode modifies referenced files. Run outside migrations with all other writers stopped.
5. The delete trigger records work transactionally. A worker checks references again every minute, processes up to 100 committed entries and stops after five failures per key. Inspect `pending_attachment_deletions` for exhausted rows. Fix filesystem access, then reset only reviewed keys with `UPDATE pending_attachment_deletions SET attempts=0, next_attempt=now() WHERE storage_key=:'reviewed_key' AND attempts>=5;`. Missing files count as successful deletions. Repeat report mode to verify.

See the [integrity audit](docs/DATA_INTEGRITY_AUDIT.md) for coverage and verification limits.

## API permissions

The [API contract](docs/API_CONTRACT.md) lists all 30 keys in response order. Deploy the matching frontend with Flyway V12. Back up the database first. V5 expands legacy role and user entries, giving revocations priority on conflicts. The server reloads permissions on each authenticated request.

| Resource | GET | POST | PUT | DELETE |
|---|---|---|---|---|
| users | `users.view` | `users.create` | `users.edit` | `users.delete` |
| customers | `customers.view` | `customers.create` | `customers.edit` | `customers.delete` |
| contracts | `contracts.view` | `contracts.create` | `contracts.edit` | `contracts.delete` |
| categories | `categories.view` | `categories.create` | `categories.edit` | `categories.delete` |
| permissions | `permissions.view` | — | `permissions.edit` | — |

Ticket assignment permits staff listing. Ticket creation permits listing contracts and categories. Customers can read their own customer record. ADMIN retains all four permission-management keys. Contract scan downloads require at least one contract mutation authority.

## Verification

Point the datasource environment variables at a disposable PostgreSQL database and run `.\mvnw.cmd verify`. The integration tests apply the migration, sign in through the API, and exercise ticket visibility, workflow, request validation, and account deactivation.
