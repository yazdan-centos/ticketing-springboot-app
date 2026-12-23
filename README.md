# Ticketing API

## Local configuration

Set `SPRING_PROFILES_ACTIVE=dev` and edit `src/main/resources/application-dev.properties` to enable or disable each group of sample records. Restart the application to apply changes. Each group only fills an empty table and skips missing or ambiguous dependencies. Disabling a group preserves existing rows. Set `TICKETING_SEED_ENABLED=false` to skip all groups. The initializer stays disabled when `dev` is absent or `prod` is active.

Use Java 17 and a PostgreSQL database. Set `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` for the application. The database user needs permission to run Flyway migrations.

Set `TICKETING_JWT_SECRET` to a Base64-encoded random key of at least 32 bytes. Keep the same secret across instances. For a local PowerShell session, generate one with:

```powershell
$env:TICKETING_JWT_SECRET = node -p "require('crypto').randomBytes(32).toString('base64')"
.\mvnw.cmd spring-boot:run
```

Set `VITE_USE_MOCK=false` and `VITE_API_BASE_URL=http://localhost:8080/api` in the React client. The default allowed frontend origin is `http://localhost:5173`. Override it with `TICKETING_FRONTEND_ORIGIN`.

## First administrator

After Flyway creates the tables, use a privileged database session to provision the first administrator. Generate a password hash locally with Spring Security's `PasswordEncoderFactories.createDelegatingPasswordEncoder().encode(password)`. In psql, provide the username, email, and resulting hash when prompted:

```sql
\prompt 'Admin username: ' admin_name
\prompt 'Admin email: ' admin_email
\prompt 'Spring password hash (including {bcrypt}): ' password_hash
INSERT INTO app_users (username, full_name, email, password_hash, role, active,
                       created_at, updated_at, created_by)
VALUES (:'admin_name', :'admin_name', :'admin_email', :'password_hash', 'ADMIN', true,
        now(), now(), 'bootstrap');
```

## API permissions

The [API contract](docs/API_CONTRACT.md) lists all 30 keys in response order. Deploy the matching frontend with Flyway V5. Back up the database first. V5 expands legacy role and user entries, giving revocations priority on conflicts. The server reloads permissions on each authenticated request.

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
