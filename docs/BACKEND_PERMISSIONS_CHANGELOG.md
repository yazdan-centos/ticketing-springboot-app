# Backend Change Log — Granular Permission Authorities

**Date:** 2026-12-22  
**Type:** Breaking change (authorization catalogue and endpoint authorities)  
**Frontend source of truth:** `src/types/permissions.ts`  
**Applies to:** Spring Boot backend, database role/user permission data, and API documentation

## 1. Purpose

The broad `*.manage` action has been removed from the frontend permission catalogue and decomposed into granular CRUD authorities: `create`, `edit`, and `delete`. The backend must be updated so that:

- authority checks on controllers/services match the new keys,
- role defaults and stored user overrides no longer contain `*.manage`,
- login/refresh/me responses emit only the new keys, in catalogue order,
- the ADMIN account can never lock itself out of access-control management.

The frontend catalogue is the single source of truth. Do not introduce aliases into API responses; legacy keys are only handled during the optional migration window described in Section 7.

## 2. Summary of changes

| Module | Previous actions | New actions |
|---|---|---|
| users | `view`, `manage` | `view`, `create`, `edit`, `delete` |
| customers | `view`, `manage` | `view`, `create`, `edit`, `delete` |
| contracts | `view`, `manage` | `view`, `create`, `edit`, `delete` |
| categories | `view`, `manage` | `view`, `create`, `edit`, `delete` |
| permissions | `manage` | `view`, `create`, `edit`, `delete` |

Notes:

- `permissions.view` was added intentionally. The permissions screen is readable, and the frontend route/navigation guard now requires `permissions.view`; changing permissions requires `permissions.edit`.
- `permissions.create` and `permissions.delete` exist in the catalogue for consistency with the other modules, but the current API has no create/delete permission endpoints. Keep them as valid keys; do not reject them as unknown. If endpoints are added later, map `POST` to `create` and `DELETE` to `delete`.
- `dashboard` and `tickets` are unchanged.

## 3. New authority catalogue (30 keys, catalogue order)

1. `dashboard.view`
2. `tickets.view`
3. `tickets.viewAll`
4. `tickets.create`
5. `tickets.edit`
6. `tickets.delete`
7. `tickets.assign`
8. `tickets.changeStatus`
9. `tickets.comment`
10. `tickets.internalNotes`
11. `users.view`
12. `users.create`
13. `users.edit`
14. `users.delete`
15. `customers.view`
16. `customers.create`
17. `customers.edit`
18. `customers.delete`
19. `contracts.view`
20. `contracts.create`
21. `contracts.edit`
22. `contracts.delete`
23. `categories.view`
24. `categories.create`
25. `categories.edit`
26. `categories.delete`
27. `permissions.view`
28. `permissions.create`
29. `permissions.edit`
30. `permissions.delete`

All permission arrays returned by the API (`/auth/login`, `/auth/me`, `/permissions/roles`, `/permissions/users/{id}`) must use these keys in this order.

## 4. Endpoint authorization matrix

| Endpoint | Previous authority | New authority |
|---|---|---|
| `GET /api/users` | `users.view` or `tickets.assign` | unchanged |
| `GET /api/users/{id}` | `users.view` | unchanged |
| `POST /api/users` | `users.manage` | `users.create` |
| `PUT /api/users/{id}` | `users.manage` | `users.edit` |
| `DELETE /api/users/{id}` | `users.manage` | `users.delete` |
| `GET /api/customers`, `GET /api/customers/{id}` | `customers.view` (plus existing self-customer exception) | unchanged |
| `POST /api/customers` | `customers.manage` | `customers.create` |
| `PUT /api/customers/{id}` | `customers.manage` | `customers.edit` |
| `DELETE /api/customers/{id}` | `customers.manage` | `customers.delete` |
| `GET /api/contracts` | `contracts.view` or `tickets.create` | unchanged |
| `GET /api/contracts/{id}` | `contracts.view` | unchanged |
| `POST /api/contracts` | `contracts.manage` | `contracts.create` |
| `PUT /api/contracts/{id}` | `contracts.manage` | `contracts.edit` |
| `DELETE /api/contracts/{id}` | `contracts.manage` | `contracts.delete` |
| `GET /api/categories` | `categories.view` or `tickets.create` | unchanged |
| `GET /api/categories/{id}` | `categories.view` | unchanged |
| `POST /api/categories` | `categories.manage` | `categories.create` |
| `PUT /api/categories/{id}` | `categories.manage` | `categories.edit` |
| `DELETE /api/categories/{id}` | `categories.manage` | `categories.delete` |
| `GET /api/permissions/roles` | `permissions.manage` | `permissions.view` |
| `PUT /api/permissions/roles/{role}` | `permissions.manage` | `permissions.edit` |
| `GET /api/permissions/users/{id}` | `permissions.manage` | `permissions.view` |
| `PUT /api/permissions/users/{id}` | `permissions.manage` | `permissions.edit` |

Keep existing OR alternatives, row-scope rules, and response/error semantics unchanged. Only the authority names change.

## 5. Backend implementation checklist

### 5.1 Authority constants / enum

Replace every hard-coded `*.manage` string with the new authority constants. Prefer a single enum or constants class mirroring Section 3 so controller annotations, seeding, and sanitization cannot drift.

Search the backend for:

```text
users.manage
customers.manage
contracts.manage
categories.manage
permissions.manage
```

There should be zero matches after migration, except in legacy migration/compatibility code if you implement Section 7.

### 5.2 Controller and service guards

Update `@PreAuthorize`, `hasAuthority(...)`, custom interceptors, method security expressions, and any service-level checks:

- `POST` handlers require `*.create`.
- `PUT`/`PATCH` handlers require `*.edit`.
- `DELETE` handlers require `*.delete`.
- Permission read endpoints require `permissions.view`.
- Permission update endpoints require `permissions.edit`.

Do not use prefix/wildcard matching such as `hasAuthority('users.' + ...)` without validating against the exact catalogue; authority comparison is exact and case-sensitive.

### 5.3 Role defaults

Recommended initial role defaults after migration:

| Role | Defaults |
|---|---|
| ADMIN | All 30 catalogue keys |
| MANAGER | `dashboard.view`, `tickets.view`, `tickets.viewAll`, `tickets.create`, `tickets.edit`, `tickets.assign`, `tickets.changeStatus`, `tickets.comment`, `tickets.internalNotes`, `users.view`, `customers.view`, `customers.create`, `customers.edit`, `customers.delete`, `contracts.view`, `contracts.create`, `contracts.edit`, `contracts.delete`, `categories.view` |
| EXPERT | `dashboard.view`, `tickets.view`, `tickets.edit`, `tickets.changeStatus`, `tickets.comment`, `tickets.internalNotes`, `customers.view`, `contracts.view` |
| CUSTOMER | `dashboard.view`, `tickets.view`, `tickets.create`, `tickets.comment` |

The MANAGER expansion reflects the previous `customers.manage` and `contracts.manage` defaults: `manage` becomes `create` + `edit` + `delete`.

### 5.4 Database migration (role defaults and user overrides)

Existing rows containing `*.manage` become unknown keys after deployment and will be dropped on the next sanitize/write, silently removing access. Migrate stored data before or together with the backend release.

For every table storing permission keys (role defaults and user grants/revokes — adapt table/column names to your schema), expand each legacy key into three rows:

| Legacy key | Expanded keys |
|---|---|
| `users.manage` | `users.create`, `users.edit`, `users.delete` |
| `customers.manage` | `customers.create`, `customers.edit`, `customers.delete` |
| `contracts.manage` | `contracts.create`, `contracts.edit`, `contracts.delete` |
| `categories.manage` | `categories.create`, `categories.edit`, `categories.delete` |
| `permissions.manage` | `permissions.view`, `permissions.create`, `permissions.edit`, `permissions.delete` |

Migration rules:

1. Expand role defaults and user overrides independently.
2. Deduplicate when the target key already exists (for example, a user already granted `users.edit` and also granted `users.manage`).
3. Remove the legacy `*.manage` rows after expansion.
4. For user revokes, preserve semantics: a legacy revoke of `X.manage` should revoke all three expanded keys (or all four for `permissions.manage`).
5. Ensure the ADMIN role ends with all `permissions.*` keys (and in practice all 30 keys).

Illustrative PostgreSQL migration shape (verify table/column names first):

```sql
-- Repeat for each affected table and each mapping.
INSERT INTO role_permissions (role, permission)
SELECT rp.role, 'users.create'
FROM role_permissions rp
WHERE rp.permission = 'users.manage'
ON CONFLICT DO NOTHING;

INSERT INTO role_permissions (role, permission)
SELECT rp.role, 'users.edit'
FROM role_permissions rp
WHERE rp.permission = 'users.manage'
ON CONFLICT DO NOTHING;

INSERT INTO role_permissions (role, permission)
SELECT rp.role, 'users.delete'
FROM role_permissions rp
WHERE rp.permission = 'users.manage'
ON CONFLICT DO NOTHING;

DELETE FROM role_permissions WHERE permission = 'users.manage';
```

Prefer a transactional migration (Flyway/Liquibase) over manual SQL. If you cannot migrate user overrides deterministically, run the expansion in application code at startup inside a transaction and log counts per legacy key.

### 5.5 Permission sanitization and ordering

`PUT /api/permissions/roles/{role}` and `PUT /api/permissions/users/{id}` already drop unknown keys and duplicates and sort in catalogue order. Update the valid-key set to the 30 keys in Section 3.

- Legacy `*.manage` keys sent by an old client must be rejected/dropped as unknown unless you implement the compatibility window in Section 7.
- `permissions.view`, `permissions.create`, `permissions.edit`, and `permissions.delete` must all be accepted as valid keys.
- Keep the existing rule that omitted or null permission arrays are treated as empty.
- `GET /api/permissions/users/{id}` must return `rolePermissions`, `granted`, `revoked`, and `effective` using only new keys in catalogue order.

### 5.6 ADMIN lock-out protection

Previously the backend rejected an update that would remove `permissions.manage` from ADMIN. Replace that rule:

- Minimum requirement: ADMIN must retain `permissions.view` and `permissions.edit`; otherwise the role can no longer open the permissions screen or save changes.
- Recommended rule (matches frontend UI): ADMIN must retain all `permissions.*` keys (`view`, `create`, `edit`, `delete`). The frontend locks all `permissions.*` cells for ADMIN.
- Apply the same protection to `PUT /api/permissions/users/{id}` when the target user is ADMIN and the operation revokes ADMIN's protected keys.

Update error messages and tests that mention `permissions.manage`.

### 5.7 Authentication payload and sessions

- `/auth/login`, `/auth/me`, and any refresh endpoint must return effective permissions computed from the new catalogue only.
- Existing JWTs/sessions that embed legacy `*.manage` authorities will fail the new frontend guards and backend checks. Either:
  - force token invalidation/re-login as part of the release, or
  - translate legacy authorities at authentication/authorization time during the transition window (Section 7).

## 6. Breaking-change impact

| Area | Impact |
|---|---|
| Old frontend + new backend | Old clients send/expect `*.manage`; they will receive 403s on mutations and lose menu access. Deploy together or use compatibility window. |
| New frontend + old backend | New granular authorities are unknown to the old backend; mutation endpoints will return 403. |
| Stored DB permissions | Legacy `*.manage` rows become invalid and are dropped on save unless migrated. |
| Existing sessions | Tokens containing legacy authorities no longer authorize the new guards/endpoints. |
| API docs/examples | Still reference `*.manage` and the old count (19 keys). Must be updated. |

## 7. Recommended rollout and compatibility window

If zero-downtime deployment is required:

1. **Deploy backend first with dual-read support**:
   - Recognize legacy `X.manage` as equivalent to `X.create` + `X.edit` + `X.delete` when evaluating authorities.
   - Recognize `permissions.manage` as equivalent to all `permissions.*` keys.
   - On permission writes from old clients, expand legacy input keys before sanitizing/storing.
   - Continue returning only new keys in responses, so the new frontend works.
2. **Migrate database rows** (Section 5.4).
3. **Deploy the frontend** that sends/expects only granular keys.
4. **Remove legacy aliases** after old tokens expire and all clients are upgraded.

If atomic deployment is possible, skip dual-read support and deploy backend + frontend together.

## 8. Test checklist

Add or update automated tests for:

- Each `POST`/`PUT`/`DELETE` endpoint rejects callers lacking the specific granular key with 403.
- A caller with only `*.create` can create but cannot edit or delete; only `*.edit` can edit; only `*.delete` can delete.
- Existing OR alternatives still work:
  - `GET /api/users` with `tickets.assign` (staff-only behavior preserved),
  - `GET /api/contracts` and `GET /api/categories` with `tickets.create`,
  - existing customer self-access rule.
- `GET /api/permissions/roles` and `GET /api/permissions/users/{id}` require `permissions.view`; `PUT` endpoints require `permissions.edit`.
- `PUT /api/permissions/roles/ADMIN` fails when ADMIN would lose protected `permissions.*` keys.
- `PUT /api/permissions/users/{adminId}` cannot revoke ADMIN's protected keys.
- Unknown keys (including legacy `*.manage`) are dropped from responses and writes (unless compatibility mode is enabled).
- Effective permission order matches the 30-key catalogue order.
- Login and `/auth/me` responses contain only new keys.
- Migration test: seed legacy role/user rows, run migration, verify expansion, deduplication, revoke semantics, and ADMIN completeness.

## 9. Documentation to update

Update these files when the backend is changed:

- `README.md`: REST contract table rows for users/customers/contracts/categories and permissions (currently mention `*.manage` and `permissions.manage`).
- `docs/API_CONTRACT.md`:
  - Wire conventions: catalogue count `19` → `30` and the authority table.
  - Access lines for `POST`/`PUT`/`DELETE` users, customers, contracts, categories.
  - Access lines for all `/api/permissions/*` endpoints.
  - Response examples containing `*.manage` (notably `/permissions/roles` and permission update responses).
  - ADMIN protection error text (`ADMIN would lose permissions.manage` → new protected keys).
  - Role defaults table (MANAGER expansion).
- Any Postman collection, OpenAPI/Swagger annotations, seed scripts, or integration fixtures that hard-code `*.manage`.

## 10. Rollback notes

- Keep a database backup before running the permission-key migration.
- Rolling back to the previous backend requires restoring the legacy `*.manage` keys; a down-migration should collapse each granular set back to `manage` only if all three/four keys were present, or keep granular rows and let the old backend ignore unknown keys (verify behavior before relying on this).
- Because tokens and stored permissions change shape, coordinate rollback with the frontend version.