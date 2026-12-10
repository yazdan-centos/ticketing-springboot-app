# Ticketing API

## Local configuration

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

## API coverage

- `POST /api/auth/login` accepts username and password. Send the returned access token as `Authorization: Bearer <token>`. Tokens expire after 30 minutes. `GET /api/auth/me` returns the current user's supported permissions.
- `/api/users` supports paginated listing, detail, creation, update, and deletion. Managers can read users. Administrators can also manage them.
- `/api/tickets` supports paginated listing, detail, creation, update, and deletion. Use `POST /api/tickets/{id}/assign` and `POST /api/tickets/{id}/status` for workflow changes. Administrators and managers see every ticket. Other users see tickets they created, tickets assigned to them, or tickets for their organization.
- Customer, category, and contract IDs are external references in this initial schema. Their display names and contract codes are nullable. Comments, reference-data management, dashboard statistics, and permission overrides are outside this first implementation.

## Verification

Point the datasource environment variables at a disposable PostgreSQL database and run `.\mvnw.cmd verify`. The integration tests apply the migration, sign in through the API, and exercise ticket visibility, workflow, request validation, and account deactivation.
