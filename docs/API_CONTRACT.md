# Ticketing API contract

Spring Boot 4.2 · Java 17 · React 18 client. All paths include `/api`. Send and receive JSON (`application/json`), except that 204 has an empty body. Examples are illustrative records. Path `{id}` is an integer resource ID, and `{role}` is a case-sensitive Role.

## Wire conventions

- Emit Gregorian `yyyy-MM-dd` for contract start/end (Java LocalDate) and ticket date filters. Emit UTC ISO-8601 instants for timestamps. Only the frontend converts to Jalali.
- Protected routes take `Authorization: Bearer <JWT>`. Verify signature and expiration, resolve an active user by subject, then evaluate current permissions on every request. Effective permissions are (role defaults ∪ grants) − revokes, in catalogue order. An OR between keys grants either authority.
- Permission arrays follow the **30** keys in `src/types/permissions.ts` in catalogue order.

| Module | Exact authorities in catalogue order |
|---|---|
| dashboard | `dashboard.view` |
| tickets | `tickets.view`, `tickets.viewAll`, `tickets.create`, `tickets.edit`, `tickets.delete`, `tickets.assign`, `tickets.changeStatus`, `tickets.comment`, `tickets.internalNotes` |
| users | `users.view`, `users.create`, `users.edit`, `users.delete` |
| customers | `customers.view`, `customers.create`, `customers.edit`, `customers.delete` |
| contracts | `contracts.view`, `contracts.create`, `contracts.edit`, `contracts.delete` |
| categories | `categories.view`, `categories.create`, `categories.edit`, `categories.delete` |
| permissions | `permissions.view`, `permissions.create`, `permissions.edit`, `permissions.delete` |

### Lists

All paged routes apply visibility and filters (AND), then sort, then slice. Every query parameter is optional. Missing filters impose no restriction. The client drops null, empty and undefined values. `search` is a trimmed, case-insensitive substring on any of the fields listed in the endpoint. Other filters match exactly.

| Parameter | Type and behavior |
|---|---|
| page | Zero-based integer, default 0. Clamp to [0, totalPages − 1]. |
| size | Integer, default 10. Clamp to [1, 1000]. Client listAll fetches successive pages at size 1000. |
| sort | One scalar response field and direction, e.g. `title,asc`. Default listed per endpoint. Omitted direction means asc. Numbers sort numerically, other values as Persian-locale text with null as empty string. |

Map Spring Data results to `{content,page,size,totalElements,totalPages,first,last}`. Counts refer to filtered rows, before slicing. totalPages = max(1, ceil(totalElements/size)). Empty results return page 0 and both flags true. Return the clamped page index and effective size.

DECISION: Preserve the mock's permissive query parsing. Nonnumeric page/size use defaults, nonnumeric ID filters and invalid booleans are ignored, and unknown enum filter values match no rows. Only lowercase true/false parse as booleans. Use stable ordering for unknown sort fields and asc for directions other than desc. Allowlist sort fields from the projected row.

DECISION: Return 400 for fractional pagination and malformed date filters. Integer page metadata and real calendar dates give these otherwise unspecified inputs unambiguous semantics.

### Errors

All endpoint error lists use ApiError. The timestamp is the current instant, status is the HTTP status, error is its reason phrase, message is a Persian sentence describing the action and cause, and path is the resource path relative to /api without query. Include fieldErrors (field name → message) when available, including field-specific conflicts.

```json
{"timestamp":"2026-12-05T08:30:00.000Z","status":400,"error":"Bad Request","message":"ثبت قرارداد انجام نشد، چون تاریخ پایان نمی‌تواند قبل از تاریخ شروع باشد.","path":"/contracts","fieldErrors":{"endDate":"تاریخ پایان نمی‌تواند قبل از تاریخ شروع باشد."}}
```

401 on protected routes covers missing, invalid or expired JWT and missing or disabled principal. 403 means the authenticated caller fails the endpoint access rule. 404 on scoped ticket routes covers both missing and invisible tickets. 409 covers uniqueness, dependency, concurrent edit and ticket state conflicts.

DECISION: Use 400 for malformed JSON, incorrect body types, missing required fields, form validation and explicit mock validation failures. The DTO permits 422 Unprocessable Entity but no current handler emits it.

### Integrity and concurrent edits

- JSON bodies and JSON multipart parts require exact scalar types. Fractional or quoted IDs, numeric enums, numbers supplied for text fields, and quoted or numeric booleans return 400. Query parsing is unchanged.
- User, customer and category list items and detail responses include a nonnegative integer `version`. On PUT include the version originally retrieved. Missing, null or negative versions return 400. A stale version or concurrent write returns 409. Reload and merge before retrying. POST may omit the field. Only the server assigns versions.
- Passwords supplied for creation or replacement require at least six characters and at most 72 UTF-8 bytes. An omitted or empty password on PUT preserves the existing hash. Invalid replacements return 400 with a password field error.
- Permission arrays accept strings only. Ignore unknown strings and remove duplicates. An omitted or null array means empty. A non-string item rejects the entire write with 400.
- Contract scans must decode as PDF or JPG within 10 MiB. PDF limits are 1,000 pages and 64 MiB of decoded page content. JPEGs allow up to 25 million pixels. Empty or corrupt scans return 400. Oversize uploads return 413. Ticket comments allow up to five files of 10 MiB each.
- Ticket customer and assignee references are checked after applying caller overrides. A submitted but ignored reference must still have the documented JSON type.

### Request schemas

Every listed property is required unless explicitly optional. Nullable properties accept JSON null. IDs are positive integers. Strings described with a maximum are trimmed and nonblank unless nullable. Enums are uppercase JSON strings. Role = ADMIN | MANAGER | EXPERT | CUSTOMER. Priority = LOW | MEDIUM | HIGH | URGENT. ContractStatus = ACTIVE | SUSPENDED | EXPIRED. SLA = BASIC | STANDARD | PREMIUM. TicketStatus values appear in the transition table.

DECISION: Use the React form schemas for lengths and email/mobile validation where handlers only cast DTOs. Fields without a stated maximum have no application length cap. Accept seeded customer landline numbers on customer writes as well as the form's mobile format so existing records round-trip. For mobile validation convert digits to Latin and remove whitespace before matching `^(\\+98|0)?9\\d{9}$`.

| Body | JSON fields and constraints |
|---|---|
| UserRequest | username string 3–40, ASCII letters/digits/underscore/dot/hyphen, trimmed and unique ignoring case. fullName string max 100. email trimmed valid email string. phone nullable mobile string (empty → null). role Role. active boolean. customerId nullable ID, existing customer required for CUSTOMER, stored null otherwise. password string required on POST (min 6), optional on PUT (omitted or empty preserves current, otherwise min 6). |
| CustomerRequest | name string max 120. contactName string max 100. phone required phone string. email trimmed valid email string. address nullable string max 300 (empty → null). active boolean. |
| ContractRequest | code string max 40, trimmed and unique ignoring case. title string max 150. customerId existing customer ID. startDate and endDate date strings, endDate ≥ startDate. sla SLA. status ContractStatus. |
| CategoryRequest | name string max 80. description nullable string max 300 (empty → null). active boolean. |
| TicketRequest | title string max 150. description string max 4000. priority Priority. categoryId existing category ID. customerId existing customer ID. contractId nullable ID of a contract belonging to the effective customer. assigneeId nullable active non-CUSTOMER user ID. Apply customer/assignee overrides before reference checks. |

### Ticket scope and lifecycle

A ticket is visible with `tickets.viewAll`, or if the caller created it, is assigned to it, or has a non-null customerId equal to its customerId. Apply the endpoint authority independently. Ticket.code is `TKT-` followed by 1000 + id. Resolve display names/codes from linked records. Every TicketDetail includes comments ordered oldest first. Include internal comments only with `tickets.internalNotes`. Comment author name and role are snapshots. Set createdAt and updatedAt on creation and advance updatedAt on edits, status changes, assignments and comments.

Persisted ticket statuses are `OPEN`, `UNASSIGNED`, `IN_PROGRESS`, `RESOLVED` and `CLOSED`. `WAITING_CUSTOMER` and `WAITING_SUPPORT` are chat-session waiting states derived from the latest public comment (`chatWaitingState`: `NONE`, `WAITING_CUSTOMER`, `WAITING_SUPPORT`); they never change the ticket status, which stays `IN_PROGRESS` while chat is waiting. Ticket responses also include nullable `resolvedAt`.

- Creation is system-controlled: a customer intake starts `OPEN`; a staff-created ticket without an assignee starts `UNASSIGNED`; a ticket created with an assignee starts `IN_PROGRESS`. Clients cannot submit a status.
- Assigning or reassigning a non-CLOSED ticket sets the assignee and status to `IN_PROGRESS` atomically. Unassigning an `IN_PROGRESS` ticket moves it to `UNASSIGNED`; other unassignments preserve status.
- Only staff with `tickets.changeStatus` may resolve or close. Resolve is allowed from `OPEN`, `UNASSIGNED` or `IN_PROGRESS` and sets `RESOLVED` with `resolvedAt`. Manual close is allowed from any non-CLOSED status. `RESOLVED` remains commentable.
- `CLOSED` is final: every ticket write (update, delete, assign, resolve, close, comments and attachments) is rejected with 409. Reads and attachment downloads remain allowed.
- The backend also closes `RESOLVED` tickets automatically after `ticketing.ticket.auto-close-days` (default 7 days, env `TICKETING_TICKET_AUTO_CLOSE_DAYS`).

| Current | Allowed domain operations |
|---|---|
| OPEN | assign -> IN_PROGRESS, resolve -> RESOLVED, close -> CLOSED |
| UNASSIGNED | assign -> IN_PROGRESS, resolve -> RESOLVED, close -> CLOSED |
| IN_PROGRESS | assign/reassign -> IN_PROGRESS, unassign -> UNASSIGNED, resolve -> RESOLVED, close -> CLOSED |
| RESOLVED | assign -> IN_PROGRESS, close -> CLOSED, comments allowed |
| CLOSED | none (read-only) |

## Auth

<details>
<summary>POST /api/auth/login</summary>

**Access** Public.  
**Query** None.  
**Body** username and password (required strings).

Trim and case-fold username. Compare the password exactly. Token lifetime is in seconds.

**Success 200**

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiI1In0.example-signature",
  "tokenType": "Bearer",
  "expiresIn": 28800,
  "user": {
    "id": 5,
    "username": "customer",
    "fullName": "Ali Rezaei",
    "role": "CUSTOMER",
    "customerId": 1,
    "permissions": [
      "dashboard.view",
      "tickets.view",
      "tickets.create",
      "tickets.comment"
    ]
  }
}
```

**ApiError** 400 invalid body. 401 invalid credentials. 403 valid credentials for disabled user.

</details>

<details>
<summary>GET /api/auth/me</summary>

**Access** JWT only.  
**Query** None.  
**Body** None.

Return the current principal and effective authorities.

**Success 200**

```json
{
  "id": 5,
  "username": "customer",
  "fullName": "Ali Rezaei",
  "role": "CUSTOMER",
  "customerId": 1,
  "permissions": [
    "dashboard.view",
    "tickets.view",
    "tickets.create",
    "tickets.comment"
  ]
}
```

**ApiError** 401.

</details>

## Dashboard

<details>
<summary>GET /api/dashboard/expert-workloads</summary>

Managers and administrators with `dashboard.view`, `users.view`, `tickets.view` and `tickets.viewAll` can retrieve the team workload with a bearer token. The response is an array ordered by expert full name and ID. Each entry contains `expertId`, `username`, `fullName`, the account flag `active`, `activeTicketCount`, and `tickets` in the same format as the ticket list items.

Active assignments include `OPEN`, `UNASSIGNED` and `IN_PROGRESS` tickets, most recently updated first, with descending ticket ID breaking ties. Experts with no active assignments have a zero count and an empty array. Inactive expert accounts are included so managers can see assignments that need transferring.

</details>

<details>
<summary>GET /api/dashboard/stats</summary>

**Access** JWT + `dashboard.view`.  
**Query** None.  
**Body** None.

Count visible tickets under Ticket scope. openTickets counts OPEN. unassignedTickets and assignedToMe exclude CLOSED. resolvedTickets counts RESOLVED plus CLOSED. Include zero buckets and the newest five visible tickets by createdAt descending. activeCustomers counts all active customers with `customers.view`, activeContracts counts all ACTIVE contracts with `contracts.view`. Return null independently for either missing authority.

**Success 200**

```json
{
  "totalTickets": 1,
  "openTickets": 1,
  "unassignedTickets": 1,
  "assignedToMe": 0,
  "resolvedTickets": 0,
  "activeCustomers": null,
  "activeContracts": null,
  "byStatus": {
    "OPEN": 1,
    "UNASSIGNED": 0,
    "IN_PROGRESS": 0,
    "RESOLVED": 0,
    "CLOSED": 0
  },
  "byPriority": {
    "LOW": 0,
    "MEDIUM": 0,
    "HIGH": 1,
    "URGENT": 0
  },
  "recentTickets": [
    {
      "id": 1,
      "code": "TKT-1001",
      "title": "Login loop",
      "description": "Signing in returns me to the login page.",
      "status": "OPEN",
      "priority": "HIGH",
      "categoryId": 4,
      "categoryName": "Bug report",
      "customerId": 1,
      "customerName": "Pars Systems",
      "contractId": 1,
      "contractCode": "CT-1405-001",
      "assigneeId": null,
      "assigneeName": null,
      "createdById": 5,
      "createdByName": "Ali Rezaei",
      "createdAt": "2026-12-05T08:30:00.000Z",
      "updatedAt": "2026-12-05T08:30:00.000Z"
    }
  ]
}
```

**ApiError** 401. 403.

</details>

## Tickets

<details>
<summary>GET /api/tickets</summary>

**Access** JWT + `tickets.view`.  
**Query** Paged (see Lists), sort default `createdAt,desc`. search on code, title, customerName. status TicketStatus, priority Priority, assigneeId/customerId/contractId/categoryId integer IDs, createdFrom/createdTo inclusive Gregorian dates compared to the UTC creation day.  
**Body** None.

Filter visible tickets before computing totals.

**Success 200**

```json
{
  "content": [
    {
      "id": 1,
      "code": "TKT-1001",
      "title": "Login loop",
      "description": "Signing in returns me to the login page.",
      "status": "OPEN",
      "priority": "HIGH",
      "categoryId": 4,
      "categoryName": "Bug report",
      "customerId": 1,
      "customerName": "Pars Systems",
      "contractId": 1,
      "contractCode": "CT-1405-001",
      "assigneeId": null,
      "assigneeName": null,
      "createdById": 5,
      "createdByName": "Ali Rezaei",
      "createdAt": "2026-12-05T08:30:00.000Z",
      "updatedAt": "2026-12-05T08:30:00.000Z"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**ApiError** 401. 403. 400 invalid pagination or date per Lists.

</details>

<details>
<summary>GET /api/tickets/{id}</summary>

**Access** JWT + `tickets.view`.  
**Query** None.  
**Body** None.

Return visible ticket detail with filtered comments.

**Success 200**

```json
{
  "id": 1,
  "code": "TKT-1001",
  "title": "Login loop",
  "description": "Signing in returns me to the login page.",
  "status": "OPEN",
  "priority": "HIGH",
  "categoryId": 4,
  "categoryName": "Bug report",
  "customerId": 1,
  "customerName": "Pars Systems",
  "contractId": 1,
  "contractCode": "CT-1405-001",
  "assigneeId": null,
  "assigneeName": null,
  "createdById": 5,
  "createdByName": "Ali Rezaei",
  "createdAt": "2026-12-05T08:30:00.000Z",
  "updatedAt": "2026-12-05T08:30:00.000Z",
  "comments": []
}
```

**ApiError** 401. 403. 404 missing or invisible ticket.

</details>

<details>
<summary>POST /api/tickets</summary>

**Access** JWT + `tickets.create`.  
**Query** None.  
**Body** TicketRequest (Request schemas) as JSON, or multipart form data with a JSON part named `ticket` containing the TicketRequest and one to five file parts named `files` (each up to 10 MiB). The ticket and files are committed together. The files are returned as attachments of an automatically created public comment.

Use caller.customerId when non-null. Without `tickets.assign` force assigneeId to null. Set createdById to caller. Initial status is system-controlled: `IN_PROGRESS` when assigned, `OPEN` for customer intake without an assignee, otherwise `UNASSIGNED` for staff-created tickets.

**Success 201**

```json
{
  "id": 1,
  "code": "TKT-1001",
  "title": "Login loop",
  "description": "Signing in returns me to the login page.",
  "status": "OPEN",
  "priority": "HIGH",
  "categoryId": 4,
  "categoryName": "Bug report",
  "customerId": 1,
  "customerName": "Pars Systems",
  "contractId": 1,
  "contractCode": "CT-1405-001",
  "assigneeId": null,
  "assigneeName": null,
  "createdById": 5,
  "createdByName": "Ali Rezaei",
  "createdAt": "2026-12-05T08:30:00.000Z",
  "updatedAt": "2026-12-05T08:30:00.000Z",
  "comments": []
}
```

**ApiError** 401. 403. 400 invalid body. 400 missing category/customer, missing or mismatched contract, or invalid assignee.

</details>

<details>
<summary>PUT /api/tickets/{id}</summary>

**Access** JWT + `tickets.edit`.  
**Query** None.  
**Body** TicketRequest (Request schemas).

Use caller.customerId when non-null. Without `tickets.assign` preserve current assignee and status. With `tickets.assign`, an assignee change follows the assignment status rules; unrelated edits preserve status, creation time and creator. Reject writes to `CLOSED` tickets with 409.

**Success 200**

```json
{
  "id": 1,
  "code": "TKT-1001",
  "title": "Login loop",
  "description": "Signing in returns me to the login page.",
  "status": "OPEN",
  "priority": "HIGH",
  "categoryId": 4,
  "categoryName": "Bug report",
  "customerId": 1,
  "customerName": "Pars Systems",
  "contractId": 1,
  "contractCode": "CT-1405-001",
  "assigneeId": null,
  "assigneeName": null,
  "createdById": 5,
  "createdByName": "Ali Rezaei",
  "createdAt": "2026-12-05T08:30:00.000Z",
  "updatedAt": "2026-12-06T09:00:00.000Z",
  "comments": []
}
```

**ApiError** 401. 403. 400 invalid body. 404 missing or invisible ticket. 400 missing category/customer, missing or mismatched contract, or invalid assignee. 409 ticket is CLOSED.

</details>

<details>
<summary>DELETE /api/tickets/{id}</summary>

**Access** JWT + `tickets.delete`.  
**Query** None.  
**Body** None.

Delete the visible ticket and all its comments atomically. Reject writes to `CLOSED` tickets with 409.

**Success 204** Empty body.

**ApiError** 401. 403. 404 missing or invisible ticket. 409 ticket is CLOSED.

</details>

<details>
<summary>POST /api/tickets/{id}/resolve</summary>

**Access** JWT + `tickets.changeStatus`, staff only.  
**Query** None.  
**Body** None.

Apply the Ticket scope. A support agent marks a non-CLOSED ticket `RESOLVED` from `OPEN`, `UNASSIGNED` or `IN_PROGRESS`, setting `resolvedAt`. `RESOLVED` remains commentable.

**Success 200**

```json
{
  "id": 1,
  "code": "TKT-1001",
  "title": "Login loop",
  "description": "Signing in returns me to the login page.",
  "status": "RESOLVED",
  "chatWaitingState": "NONE",
  "priority": "HIGH",
  "categoryId": 4,
  "categoryName": "Bug report",
  "customerId": 1,
  "customerName": "Pars Systems",
  "contractId": 1,
  "contractCode": "CT-1405-001",
  "assigneeId": null,
  "assigneeName": null,
  "createdById": 5,
  "createdByName": "Ali Rezaei",
  "createdAt": "2026-12-05T08:30:00.000Z",
  "updatedAt": "2026-12-06T09:00:00.000Z",
  "resolvedAt": "2026-12-06T09:00:00.000Z",
  "comments": []
}
```

**ApiError** 401. 403 non-staff or missing permission. 404 missing or invisible ticket. 409 ticket is CLOSED or current status cannot be resolved.

</details>

<details>
<summary>POST /api/tickets/{id}/close</summary>

**Access** JWT + `tickets.changeStatus`, staff only.  
**Query** None.  
**Body** None.

Apply the Ticket scope and mark a non-CLOSED ticket `CLOSED`. Closed tickets cannot be reopened or modified. The same transition is applied automatically to `RESOLVED` tickets older than `ticketing.ticket.auto-close-days`.

**Success 200**

```json
{
  "id": 1,
  "code": "TKT-1001",
  "title": "Login loop",
  "description": "Signing in returns me to the login page.",
  "status": "CLOSED",
  "chatWaitingState": "NONE",
  "priority": "HIGH",
  "categoryId": 4,
  "categoryName": "Bug report",
  "customerId": 1,
  "customerName": "Pars Systems",
  "contractId": 1,
  "contractCode": "CT-1405-001",
  "assigneeId": null,
  "assigneeName": null,
  "createdById": 5,
  "createdByName": "Ali Rezaei",
  "createdAt": "2026-12-05T08:30:00.000Z",
  "updatedAt": "2026-12-06T09:00:00.000Z",
  "resolvedAt": "2026-12-06T09:00:00.000Z",
  "comments": []
}
```

**ApiError** 401. 403 non-staff or missing permission. 404 missing or invisible ticket. 409 ticket is CLOSED.

</details>

<details>
<summary>POST /api/tickets/{id}/assign</summary>

**Access** JWT + `tickets.assign`.  
**Query** None.  
**Body** assigneeId (required nullable ID).

Null unassigns; unassigning an `IN_PROGRESS` ticket moves it to `UNASSIGNED`, otherwise status is preserved. Assigning any non-CLOSED ticket atomically updates the assignee and moves it to `IN_PROGRESS` (clearing `resolvedAt`). Reject writes to `CLOSED` tickets.

**Success 200**

```json
{
  "id": 1,
  "code": "TKT-1001",
  "title": "Login loop",
  "description": "Signing in returns me to the login page.",
  "status": "IN_PROGRESS",
  "chatWaitingState": "NONE",
  "priority": "HIGH",
  "categoryId": 4,
  "categoryName": "Bug report",
  "customerId": 1,
  "customerName": "Pars Systems",
  "contractId": 1,
  "contractCode": "CT-1405-001",
  "assigneeId": 3,
  "assigneeName": "Zahra Hosseini",
  "createdById": 5,
  "createdByName": "Ali Rezaei",
  "createdAt": "2026-12-05T08:30:00.000Z",
  "updatedAt": "2026-12-06T09:00:00.000Z",
  "resolvedAt": null,
  "comments": []
}
```

**ApiError** 401. 403. 400 invalid body. 404 missing or invisible ticket. 400 unknown, inactive or CUSTOMER assignee (field assigneeId). 409 ticket is CLOSED.

</details>

## Comments

<details>
<summary>POST /api/tickets/{id}/comments</summary>

**Access** JWT + `tickets.comment`.  
**Query** None.  
**Body** body (required trimmed nonblank string, max 4000), internal (required boolean).

Require `tickets.internalNotes` as well for internal=true. Set author from the caller and update parent updatedAt to the comment creation time. Public replies update the derived `chatWaitingState` but preserve the ticket lifecycle status. Reject writes to `CLOSED` tickets with 409.

**Success 201**

```json
{
  "id": 12,
  "ticketId": 1,
  "authorId": 5,
  "authorName": "Ali Rezaei",
  "authorRole": "CUSTOMER",
  "body": "The issue persists in Firefox.",
  "internal": false,
  "createdAt": "2026-12-06T09:00:00.000Z"
}
```

**ApiError** 401. 403. 400 invalid body. 404 missing or invisible ticket. 403 internal note without tickets.internalNotes. 409 ticket is CLOSED.

</details>

## Users

<details>
<summary>GET /api/users</summary>

**Access** JWT + `users.view` or `tickets.assign`.  
**Query** Paged (see Lists), sort default `id,asc`. role Role, active boolean. search on fullName, username, email.  
**Body** None.

Without users.view exclude CUSTOMER users even when role is supplied.

**Success 200**

```json
{
  "content": [
    {
      "id": 5,
      "version": 0,
      "username": "customer",
      "fullName": "Ali Rezaei",
      "role": "CUSTOMER",
      "customerId": 1,
      "email": "customer@ticketing.example.com",
      "phone": null,
      "active": true,
      "customerName": "Pars Systems",
      "createdAt": "2026-12-05T08:30:00.000Z"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**ApiError** 401. 403. 400 invalid pagination per Lists.

</details>

<details>
<summary>GET /api/users/{id}</summary>

**Access** JWT + `users.view`.  
**Query** None.  
**Body** None.

**Success 200**

```json
{
  "id": 5,
  "version": 0,
  "username": "customer",
  "fullName": "Ali Rezaei",
  "role": "CUSTOMER",
  "customerId": 1,
  "email": "customer@ticketing.example.com",
  "phone": null,
  "active": true,
  "customerName": "Pars Systems",
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 401. 403. 404 missing resource.

</details>

<details>
<summary>POST /api/users</summary>

**Access** JWT + `users.create`.
**Query** None.  
**Body** UserRequest (Request schemas).

**Success 201**

```json
{
  "id": 5,
  "version": 0,
  "username": "customer",
  "fullName": "Ali Rezaei",
  "role": "CUSTOMER",
  "customerId": 1,
  "email": "customer@ticketing.example.com",
  "phone": null,
  "active": true,
  "customerName": "Pars Systems",
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 401. 403. 400 invalid body. 400 CUSTOMER missing valid customerId. 409 duplicate username (field username).

</details>

<details>
<summary>PUT /api/users/{id}</summary>

**Access** JWT + `users.edit`.
**Query** None.  
**Body** UserRequest with required `version` (Request schemas).

Replace editable fields. Exclude the current record from uniqueness checks.

**Success 200**

```json
{
  "id": 5,
  "version": 1,
  "username": "customer",
  "fullName": "Ali Rezaei",
  "role": "CUSTOMER",
  "customerId": 1,
  "email": "customer@ticketing.example.com",
  "phone": null,
  "active": true,
  "customerName": "Pars Systems",
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 409 stale version. 401. 403. 400 invalid body. 404 missing resource. 400 CUSTOMER missing valid customerId. 409 duplicate username (field username).

</details>

<details>
<summary>DELETE /api/users/{id}</summary>

**Access** JWT + `users.delete`.
**Query** None.  
**Body** None.

Remove associated permission overrides on success.

**Success 204** Empty body.

**ApiError** 401. 403. 404 missing resource. 409 self-delete, ticket creator/assignee or comment author.

</details>

## Customers

<details>
<summary>GET /api/customers</summary>

**Access** JWT + `customers.view`.  
**Query** Paged (see Lists), sort default `id,asc`. active boolean. search on name, contactName, email.  
**Body** None.

**Success 200**

```json
{
  "content": [
    {
      "id": 1,
      "version": 0,
      "name": "Pars Systems",
      "contactName": "Ali Rezaei",
      "phone": "09121234567",
      "email": "it@pars.example.com",
      "address": null,
      "active": true,
      "createdAt": "2026-12-05T08:30:00.000Z"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**ApiError** 401. 403. 400 invalid pagination per Lists.

</details>

<details>
<summary>GET /api/customers/{id}</summary>

**Access** JWT + `customers.view` or authenticated caller with customerId equal to {id}.  
**Query** None.  
**Body** None.

**Success 200**

```json
{
  "id": 1,
  "version": 0,
  "name": "Pars Systems",
  "contactName": "Ali Rezaei",
  "phone": "09121234567",
  "email": "it@pars.example.com",
  "address": null,
  "active": true,
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 401. 403. 404 missing resource.

</details>

<details>
<summary>POST /api/customers</summary>

**Access** JWT + `customers.create`.
**Query** None.  
**Body** CustomerRequest (Request schemas).

**Success 201**

```json
{
  "id": 1,
  "version": 0,
  "name": "Pars Systems",
  "contactName": "Ali Rezaei",
  "phone": "09121234567",
  "email": "it@pars.example.com",
  "address": null,
  "active": true,
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 401. 403. 400 invalid body.

</details>

<details>
<summary>PUT /api/customers/{id}</summary>

**Access** JWT + `customers.edit`.
**Query** None.  
**Body** CustomerRequest with required `version` (Request schemas).

Replace editable fields. Exclude the current record from uniqueness checks.

**Success 200**

```json
{
  "id": 1,
  "version": 1,
  "name": "Pars Systems",
  "contactName": "Ali Rezaei",
  "phone": "09121234567",
  "email": "it@pars.example.com",
  "address": null,
  "active": true,
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 409 stale version. 401. 403. 400 invalid body. 404 missing resource.

</details>

<details>
<summary>DELETE /api/customers/{id}</summary>

**Access** JWT + `customers.delete`.
**Query** None.  
**Body** None.

**Success 204** Empty body.

**ApiError** 401. 403. 404 missing resource. 409 referenced by user, contract or ticket.

</details>

## Contracts

<details>
<summary>GET /api/contracts</summary>

**Access** JWT + `contracts.view` or `tickets.create`.  
**Query** Paged (see Lists), sort default `id,asc`. customerId integer ID, status ContractStatus. search on code, title.  
**Body** None.

Without contracts.view return only contracts matching caller.customerId (none for an unlinked caller).

**Success 200**

```json
{
  "content": [
    {
      "id": 1,
      "code": "CT-1405-001",
      "title": "Software support",
      "customerId": 1,
      "customerName": "Pars Systems",
      "startDate": "2026-03-21",
      "endDate": "2027-03-20",
      "sla": "PREMIUM",
      "status": "ACTIVE",
      "createdAt": "2026-12-05T08:30:00.000Z"
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**ApiError** 401. 403. 400 invalid pagination per Lists.

</details>

<details>
<summary>GET /api/contracts/{id}</summary>

**Access** JWT + `contracts.view`.  
**Query** None.  
**Body** None.

**Success 200**

```json
{
  "id": 1,
  "code": "CT-1405-001",
  "title": "Software support",
  "customerId": 1,
  "customerName": "Pars Systems",
  "startDate": "2026-03-21",
  "endDate": "2027-03-20",
  "sla": "PREMIUM",
  "status": "ACTIVE",
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 401. 403. 404 missing resource.

</details>

<details>
<summary>GET /api/contracts/{id}/scan/download</summary>

Requires any of `contracts.create`, `contracts.edit`, or `contracts.delete`. Returns the current scan as a PDF or JPEG attachment
with its server-generated filename and `Cache-Control: no-store`. Returns 404 if
the contract or scan is missing. Contract list, detail, create and update responses
include `scanFilename` (null when no scan is associated).

</details>

<details>
<summary>POST /api/contracts</summary>

**Access** JWT + `contracts.create`.
**Query** None.  
**Body** ContractRequest (Request schemas).

**Success 201**

```json
{
  "id": 1,
  "code": "CT-1405-001",
  "title": "Software support",
  "customerId": 1,
  "customerName": "Pars Systems",
  "startDate": "2026-03-21",
  "endDate": "2027-03-20",
  "sla": "PREMIUM",
  "status": "ACTIVE",
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 401. 403. 400 invalid body. 400 unknown customer or endDate before startDate. 409 duplicate code (field code).

</details>

<details>
<summary>PUT /api/contracts/{id}</summary>

**Access** JWT + `contracts.edit`.
**Query** None.  
**Body** ContractRequest (Request schemas).

Replace editable fields. Exclude the current record from uniqueness checks.

**Success 200**

```json
{
  "id": 1,
  "code": "CT-1405-001",
  "title": "Software support",
  "customerId": 1,
  "customerName": "Pars Systems",
  "startDate": "2026-03-21",
  "endDate": "2027-03-20",
  "sla": "PREMIUM",
  "status": "ACTIVE",
  "createdAt": "2026-12-05T08:30:00.000Z"
}
```

**ApiError** 401. 403. 400 invalid body. 404 missing resource. 400 unknown customer or endDate before startDate. 409 duplicate code (field code).

</details>

<details>
<summary>DELETE /api/contracts/{id}</summary>

**Access** JWT + `contracts.delete`.
**Query** None.  
**Body** None.

**Success 204** Empty body.

**ApiError** 401. 403. 404 missing resource. 409 referenced by ticket.

</details>

## Categories

<details>
<summary>GET /api/categories</summary>

**Access** JWT + `categories.view` or `tickets.create`.  
**Query** Paged (see Lists), sort default `id,asc`. active boolean. search on name, description.  
**Body** None.

Without categories.view force active=true regardless of requested filter.

**Success 200**

```json
{
  "content": [
    {
      "id": 4,
      "version": 0,
      "name": "Bug report",
      "description": null,
      "active": true
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

**ApiError** 401. 403. 400 invalid pagination per Lists.

</details>

<details>
<summary>GET /api/categories/{id}</summary>

**Access** JWT + `categories.view`.  
**Query** None.  
**Body** None.

**Success 200**

```json
{
  "id": 4,
  "version": 0,
  "name": "Bug report",
  "description": null,
  "active": true
}
```

**ApiError** 401. 403. 404 missing resource.

</details>

<details>
<summary>POST /api/categories</summary>

**Access** JWT + `categories.create`.
**Query** None.  
**Body** CategoryRequest (Request schemas).

**Success 201**

```json
{
  "id": 4,
  "version": 0,
  "name": "Bug report",
  "description": null,
  "active": true
}
```

**ApiError** 401. 403. 400 invalid body.

</details>

<details>
<summary>PUT /api/categories/{id}</summary>

**Access** JWT + `categories.edit`.
**Query** None.  
**Body** CategoryRequest with required `version` (Request schemas).

Replace editable fields. Exclude the current record from uniqueness checks.

**Success 200**

```json
{
  "id": 4,
  "version": 1,
  "name": "Bug report",
  "description": null,
  "active": true
}
```

**ApiError** 409 stale version. 401. 403. 400 invalid body. 404 missing resource.

</details>

<details>
<summary>DELETE /api/categories/{id}</summary>

**Access** JWT + `categories.delete`.
**Query** None.  
**Body** None.

**Success 204** Empty body.

**ApiError** 401. 403. 404 missing resource. 409 referenced by ticket.

</details>

## Permissions

<details>
<summary>GET /api/permissions/roles</summary>

**Access** JWT + `permissions.view`.
**Query** None.  
**Body** None.

DECISION: Return the four-role array directly in Role declaration order. Both permissionService.listRoles and the handler use this fixed-size array.

**Success 200**

```json
[
  {
    "role": "ADMIN",
    "permissions": [
      "dashboard.view",
      "tickets.view",
      "tickets.viewAll",
      "tickets.create",
      "tickets.edit",
      "tickets.delete",
      "tickets.assign",
      "tickets.changeStatus",
      "tickets.comment",
      "tickets.internalNotes",
      "users.view",
      "users.create",
      "users.edit",
      "users.delete",
      "customers.view",
      "customers.create",
      "customers.edit",
      "customers.delete",
      "contracts.view",
      "contracts.create",
      "contracts.edit",
      "contracts.delete",
      "categories.view",
      "categories.create",
      "categories.edit",
      "categories.delete",
      "permissions.view",
      "permissions.create",
      "permissions.edit",
      "permissions.delete"
    ]
  },
  {
    "role": "MANAGER",
    "permissions": [
      "dashboard.view",
      "tickets.view",
      "tickets.viewAll",
      "tickets.create",
      "tickets.edit",
      "tickets.assign",
      "tickets.changeStatus",
      "tickets.comment",
      "tickets.internalNotes",
      "users.view",
      "customers.view",
      "customers.create",
      "customers.edit",
      "customers.delete",
      "contracts.view",
      "contracts.create",
      "contracts.edit",
      "contracts.delete",
      "categories.view"
    ]
  },
  {
    "role": "EXPERT",
    "permissions": [
      "dashboard.view",
      "tickets.view",
      "tickets.edit",
      "tickets.changeStatus",
      "tickets.comment",
      "tickets.internalNotes",
      "customers.view",
      "contracts.view"
    ]
  },
  {
    "role": "CUSTOMER",
    "permissions": [
      "dashboard.view",
      "tickets.view",
      "tickets.create",
      "tickets.comment"
    ]
  }
]
```

**ApiError** 401. 403.

</details>

<details>
<summary>PUT /api/permissions/roles/{role}</summary>

**Access** JWT + `permissions.edit`.
**Query** None.  
**Body** permissions (PermissionKey string array).

Replace defaults. Drop unknown keys and duplicates, sort in catalogue order. DECISION: Treat omitted or null permission arrays as empty on both permission updates, matching the handlers’ nullish defaults.

**Success 200**

```json
{
  "role": "CUSTOMER",
  "permissions": [
    "dashboard.view",
    "tickets.view",
    "tickets.create",
    "tickets.comment"
  ]
}
```

**ApiError** 401. 403. 400 invalid body. 404 unknown role. 400 ADMIN would lose a protected `permissions.*` key (view, create, edit, delete).

</details>

<details>
<summary>GET /api/permissions/users/{id}</summary>

**Access** JWT + `permissions.view`.
**Query** None.  
**Body** None.

Return current defaults, stored overrides and computed effective keys.

**Success 200**

```json
{
  "userId": 5,
  "fullName": "Ali Rezaei",
  "role": "CUSTOMER",
  "rolePermissions": [
    "dashboard.view",
    "tickets.view",
    "tickets.create",
    "tickets.comment"
  ],
  "granted": [],
  "revoked": [],
  "effective": [
    "dashboard.view",
    "tickets.view",
    "tickets.create",
    "tickets.comment"
  ]
}
```

**ApiError** 401. 403. 404 missing resource.

</details>

<details>
<summary>PUT /api/permissions/users/{id}</summary>

**Access** JWT + `permissions.edit`.
**Query** None.  
**Body** granted and revoked (PermissionKey string arrays).

Replace both sets. Sanitize as for role updates. Keep grants outside the role defaults and revokes inside the defaults. Delete the override record when both are empty.

**Success 200**

```json
{
  "userId": 5,
  "fullName": "Ali Rezaei",
  "role": "CUSTOMER",
  "rolePermissions": [
    "dashboard.view",
    "tickets.view",
    "tickets.create",
    "tickets.comment"
  ],
  "granted": [
    "tickets.edit"
  ],
  "revoked": [],
  "effective": [
    "dashboard.view",
    "tickets.view",
    "tickets.create",
    "tickets.edit",
    "tickets.comment"
  ]
}
```

**ApiError** 401. 403. 400 invalid body. 404 missing resource. 400 attempted ADMIN revoke of a protected `permissions.*` key (view, create, edit, delete).

</details>

## Seed data

Use these active quick-fill accounts from `src/auth/demoAccounts.ts`. Seed password hashes that verify against the literal passwords below.

| ID | Username | Role | Password | customerId |
|---|---|---|---|---|
| 1 | admin | ADMIN | admin123 | null |
| 2 | manager | MANAGER | manager123 | null |
| 3 | expert | EXPERT | expert123 | null |
| 5 | customer | CUSTOMER | customer123 | 1 |

Seed all related records from `src/mocks/seed.ts`, preserving IDs, dates, Persian text, activity flags and relationships. Include expert2 (4), customer2 (6) and customer3 (7). Initial counts are 7 users, 5 customers, 6 contracts, 6 categories, 14 tickets and 11 comments. Start sequences above seeded IDs. User overrides start empty.

| Role | Initial permissions |
|---|---|
| ADMIN | Every catalogue key |
| MANAGER | `dashboard.view`, `tickets.view`, `tickets.viewAll`, `tickets.create`, `tickets.edit`, `tickets.assign`, `tickets.changeStatus`, `tickets.comment`, `tickets.internalNotes`, `users.view`, `customers.view`, `customers.create`, `customers.edit`, `customers.delete`, `contracts.view`, `contracts.create`, `contracts.edit`, `contracts.delete`, `categories.view` |
| EXPERT | `dashboard.view`, `tickets.view`, `tickets.edit`, `tickets.changeStatus`, `tickets.comment`, `tickets.internalNotes`, `customers.view`, `contracts.view` |
| CUSTOMER | `dashboard.view`, `tickets.view`, `tickets.create`, `tickets.comment` |

## Implementation checklist

1. **Entities** — Model the records, foreign keys, nullable associations, dates and enums in [Request schemas](#request-schemas) and [Ticket scope and lifecycle](#ticket-scope-and-lifecycle). Use separate wire DTOs and exclude stored passwords.
2. **Repositories** — Implement scoped queries, display-name projections, sorting and counts per [Lists](#lists) and [Dashboard](#dashboard). Enforce case-insensitive uniqueness and the deletion restrictions in each resource module.
3. **Services** — Apply reference checks, transactional transitions, comment filtering, and override normalization per [Tickets](#tickets), [Comments](#comments) and [Permissions](#permissions).
4. **Controllers** — Bind the documented methods, paths and DTOs. Map validation and business failures to [Errors](#errors). Verify response examples, status codes, empty deletes and page boundaries.
5. **Security/JWT config** — Implement [Auth](#auth) and [Wire conventions](#wire-conventions). Exercise every authority alternative, row-scope exception, disabled account and hidden-note case.
6. **Seed data** — Populate data.sql using [Seed data](#seed-data). Verify all four quick-fill logins and their effective authorities through /api/auth/me.

## Form option catalogs

Authenticated requests return an ordered array of objects with Persian display text in `lable` and the enum name in `value`.

<details><summary>GET /api/options/priorities</summary>

Returns the full priorities catalog.

</details>

<details><summary>GET /api/options/statuses</summary>

Returns the full statuses catalog.

</details>

<details><summary>GET /api/options/contract-statuses</summary>

Returns the full contract-statuses catalog.

</details>

<details><summary>GET /api/options/roles</summary>

Returns role codes and Persian labels.

</details>

<details><summary>GET /api/options/user-statuses</summary>

Returns active and inactive options with string values `true` and `false`.

</details>

### Chat attachments

`POST /api/tickets/{id}/comments` accepts the existing JSON body for text replies. For attachments, send multipart form data with a JSON part named `comment` containing the same body and internal flag, and one to five file parts named `files`. Each file can be up to 10 MiB. The comment and files are committed together. Comment responses and ticket detail include an `attachments` array with `id`, `fileName`, and byte `size`.

<details><summary>GET /api/tickets/{id}/attachments/{attachmentId}/download</summary>

Downloads a file as an attachment. The caller must be able to view the ticket and its comment. Internal attachments require internal-note permission.

</details>

## Real-time ticket reply notifications

The server also exposes a Spring STOMP-over-WebSocket endpoint at `/api/ws`. The HTTP handshake is permitted without a bearer token so browser clients can send credentials in the STOMP `CONNECT` frame; the token is never placed in a URL.

- Send the existing JWT in the STOMP `CONNECT` frame header `Authorization: Bearer <token>`. The server validates it with the same signing key, expiration check and active-user resolution used by HTTP requests.
- Every authenticated role may subscribe only to `/user/queue/ticket-replies`. The server rejects unauthenticated subscriptions, any other destination (including `/user/{otherId}/...`) and all client `SEND` frames.
- A public reply from an `ADMIN`, `MANAGER` or `EXPERT` goes only to active `CUSTOMER` users in the ticket's customer organisation.
- A public `CUSTOMER` reply goes to the assigned active `EXPERT`, if any. Active `MANAGER` and `ADMIN` users also receive it when the ticket is unassigned or its priority is `HIGH` or `URGENT`. A `LOW` or `MEDIUM` ticket assigned to a manager or admin produces no staff notification.
- Staff need effective `tickets.view` and visibility through `tickets.viewAll`, ticket creation, assignment or membership in the ticket's customer organisation. Role defaults and individual grants and revocations apply.
- Delivery happens after commit, once per recipient ID, excluding the author. Internal notes, rolled-back replies and opening attachment comments from multipart ticket creation produce no notifications. A delivery failure leaves the HTTP response and other recipients unaffected. Notifications are never persisted.
- Allowed WebSocket origins reuse `ticketing.cors.allowed-origins`.

Example of a public reply on an unassigned ticket

```json
{
  "eventId": "b0f6c5f2-4f24-4a0e-9a9b-3f7f6f2e4e2a",
  "ticketId": 1,
  "ticketCode": "TKT-1001",
  "ticketTitle": "Login panel error",
  "occurredAt": "2026-12-25T10:00:00.000Z",
  "authorRole": "CUSTOMER",
  "assigneeId": null,
  "priority": "HIGH"
}
```

Each event has a UUID string `eventId`, a non-blank ticket title and an ISO-8601 instant `occurredAt`. The `authorRole` is `CUSTOMER`, `EXPERT`, `MANAGER` or `ADMIN`. The `priority` is `LOW`, `MEDIUM`, `HIGH` or `URGENT`. The server always includes `assigneeId` as a numeric user ID or explicit JSON `null` when unassigned.

The payload excludes comment bodies, internal notes, author names and customer information. Clients can refresh the ticket through the authenticated REST endpoint.
