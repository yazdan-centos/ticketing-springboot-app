# Data integrity audit after V12

The review uses the 143 rules in the original service-layer audit. The original classification was 112 present, 20 partial and 11 missing. After implementation, the code review classifies 143 as present, 0 partial and 0 missing. These counts describe implementation coverage. A rule can be present without a dedicated automated test.

| Service | Rules | Previously partial | Previously missing | Present after changes |
|---|---:|---:|---:|---:|
| User | 22 | 2 | 3 | 22 |
| Customer | 15 | 0 | 2 | 15 |
| Category | 11 | 0 | 2 | 11 |
| Contract | 21 | 5 | 1 | 21 |
| Ticket | 41 | 8 | 1 | 41 |
| Permission | 16 | 4 | 1 | 16 |
| Auth | 9 | 1 | 1 | 9 |
| Dashboard | 8 | 0 | 0 | 8 |

## Verification evidence

- The local V6 database was inspected read-only. Preflight found no violations. Its 7 users, 14 tickets and 5 attachments were left unchanged. All five UUID files were readable and matched their metadata sizes. No unreferenced files were observed. Repeat preflight on the deployment snapshot.
- Disposable PostgreSQL 15 databases exercised clean migration, development seeding and a separate V6 upgrade fixture. IntegrityMigrationTests verifies the preflight query, catalogue parity, SQL constraints, preserved rows and deletion trigger.
- ConcurrentIntegrityTests exercises independent service transactions, including visibility of committed role and activation changes, simultaneous edits, duplicate keys and attachment rollback and retries. TicketServiceImplTests checks all 25 status pairs.
- TicketingSpringbootAppApplicationTests covers authenticated requests, multipart data, validation errors, access, dependency checks and replacement semantics. ContractScanStorageTests checks valid and malformed scans and rollback.
- The React type check, production build and mock router checks cover the matching client changes. Browser interaction and production deployment were outside this verification.
- BR-01 through BR-17 remain policy questions outside the audit counts. In particular, assignment eligibility is enforced at assignment time. A later role change does not automatically transfer tickets.

## UserServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| create, update | Username required, 3–40 characters, permitted ASCII characters | Present | Present | UserRequest.java, UserController.java |
| create, update | Case-insensitive username uniqueness, excluding the current user | Present | Present | UserServiceImpl.java, UserRepository.java, ServiceSupport.java |
| create, update | Full name required, maximum 100 characters | Present | Present | UserRequest.java, UserMapper.java |
| create, update | Valid, required email with maximum 100 characters | Present | Present | UserRequest.java, UserMapper.java |
| create, update | Email uniqueness using the existing exact comparison policy | Present | Present | UserServiceImpl.java, UserRepository.java |
| create, update | Optional phone must be a normalized valid mobile number | Present | Present | UserServiceImpl.java, ServiceSupport.java |
| create, update | Role must be a supported, non-null value | Partial | Present | V7 supported role check |
| create, update | Active flag required and persisted as a non-null boolean | Present | Present | UserRequest.java, User.java |
| create, update | CUSTOMER must have a customer, other roles must have no customer | Partial | Present | V7 conditional customer check and UserServiceImpl.save |
| create, update | Referenced customer must exist | Present | Present | UserServiceImpl.java, ServiceSupport.java |
| create, update | Password required on creation, minimum six characters, preserve omitted or empty update password | Present | Present | UserServiceImpl.java |
| create, update | Password must be compatible with the configured encoder's maximum input length | Missing | Present | UserServiceImpl.save checks UTF-8 bytes before encoding |
| create, update | Password must be encoded before storage | Present | Present | UserServiceImpl.java, ApiSecurity.java |
| create, update | Reject incorrect JSON types, including numeric roles and numeric passwords | Missing | Present | JacksonConfig and UserRequest |
| update | Target user must exist | Present | Present | UserServiceImpl.java, ServiceSupport.java |
| update | Prevent concurrent updates from silently overwriting one another | Missing | Present | Versioned user DTO and entity, row lock and stale version check |
| delete | Prevent deleting the authenticated user | Present | Present | UserServiceImpl.java |
| delete | Target user must exist | Present | Present | UserServiceImpl.java |
| delete | Prevent deletion of ticket creators, assignees and comment authors | Present | Present | UserServiceImpl.java, TicketRepository.java, TicketCommentRepository.java |
| delete | Remove dependent permission overrides consistently | Present | Present | User.java, UserServiceImpl.java |
| create, update, delete | Require corresponding user-management authority | Present | Present | UserController.java, ApiSecurity.java |
| list | Restrict customer accounts when caller only has assignment permission | Present | Present | UserServiceImpl.java |

## CustomerServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| create, update | Customer name required, maximum 120 characters | Present | Present | CustomerRequest.java, CustomerMapper.java |
| create, update | Contact name required, maximum 100 characters | Present | Present | CustomerRequest.java |
| create, update | Phone required, valid normalized mobile or supported landline | Present | Present | CustomerRequest.java, CustomerServiceImpl.java, ServiceSupport.java |
| create, update | Email required, valid and maximum 100 characters | Present | Present | CustomerRequest.java |
| create, update | Address optional, maximum 300 characters, normalize blank to null | Present | Present | CustomerRequest.java, CustomerMapper.java, TextMapper.java |
| create, update | Active flag required and non-null | Present | Present | CustomerRequest.java, Customer.java |
| create, update | Reject incorrect JSON types for names, phone and boolean fields | Missing | Present | JacksonConfig and CustomerRequest |
| create | Creation timestamp generated and required | Present | Present | Customer.java |
| update, delete | Customer must exist | Present | Present | CustomerServiceImpl.java, ServiceSupport.java |
| update | Detect conflicting concurrent modifications | Missing | Present | Customer version comparison and JPA optimistic locking |
| delete | Prevent deletion when contracts reference customer | Present | Present | CustomerServiceImpl.java, ContractRepository.java |
| delete | Prevent deletion when users reference customer | Present | Present | CustomerServiceImpl.java, UserRepository.java |
| delete | Prevent deletion when tickets reference customer | Present | Present | CustomerServiceImpl.java, TicketRepository.java |
| get | Allow customer access to their own record or require general viewing permission | Present | Present | CustomerController.java, ApiSecurity.java |
| create, update, delete | Require corresponding customer-management authority | Present | Present | CustomerController.java, ApiSecurity.java |

## CategoryServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| create, update | Category name required, maximum 80 characters | Present | Present | CategoryRequest.java, CategoryController.java |
| create, update | Normalize category name before checking and saving | Present | Present | CategoryServiceImpl.java, CategoryMapper.java, TextMapper.java |
| create, update | Unique category name, excluding current record | Present | Present | CategoryServiceImpl.java, CategoryRepository.java |
| create, update | Optional description, maximum 300 characters, blank becomes null | Present | Present | CategoryRequest.java, CategoryMapper.java, TextMapper.java |
| create, update | Required active flag, non-null storage | Present | Present | CategoryRequest.java, Category.java |
| create, update | Reject non-string names and non-boolean active values | Missing | Present | JacksonConfig and CategoryRequest |
| update, delete | Target category must exist | Present | Present | CategoryServiceImpl.java |
| update | Detect conflicting concurrent modifications | Missing | Present | Category version comparison and JPA optimistic locking |
| delete | Prevent deletion of categories referenced by tickets | Present | Present | CategoryServiceImpl.java, TicketRepository.java |
| list | Restrict users without general category viewing permission to active categories | Present | Present | CategoryServiceImpl.java, CategoryController.java |
| create, update, delete | Require corresponding category-management authority | Present | Present | CategoryController.java, ApiSecurity.java |

## ContractServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| create, update | Contract code required, trimmed, maximum 40 characters | Present | Present | ContractRequest.java, ContractMapper.java |
| create, update | Case-insensitive contract-code uniqueness, excluding current contract | Present | Present | ContractServiceImpl.java, ContractRepository.java |
| create, update | Title required, maximum 150 characters | Present | Present | ContractRequest.java, ContractMapper.java |
| create, update | Positive, existing customer reference | Present | Present | ContractRequest.java, ContractServiceImpl.java |
| create, update | Start and end dates required | Present | Present | ContractRequest.java, Contract.java |
| create, update | End date must be greater than or equal to start date | Partial | Present | V8 date range check and ContractServiceImpl.save |
| create, update | SLA must be a supported, non-null value | Partial | Present | V8 SLA check |
| create, update | Contract status must be a supported, non-null value | Partial | Present | V8 status check |
| create, update | Reject fractional IDs, numeric enum values and incorrect JSON field types | Missing | Present | JacksonConfig for both contract request formats |
| create, update | Apply the same validations to JSON and multipart requests | Present | Present | ContractController.java, ContractServiceImpl.java |
| create | Creation timestamp generated and non-null | Present | Present | Contract.java |
| update | Target contract exists and is locked during modification | Present | Present | ContractServiceImpl.java, ContractRepository.java |
| update | Prevent moving a referenced contract to another customer | Partial | Present | V8 composite key and V9 composite foreign key |
| create, update with scan | Scan must be nonempty and no larger than 10 MB | Present | Present | ContractScanStorage.java |
| create, update with scan | Scan must be a valid PDF or JPEG | Partial | Present | ContractScanStorage strict PDFBox parsing and bounded JPEG decoding |
| create, update with scan | Generate safe filename and remove newly written files on rollback | Present | Present | ContractScanStorage.java |
| downloadScan | Contract and scan must exist, filename must be safe and file readable | Present | Present | ContractServiceImpl.java, ContractScanStorage.java, ContractController.java |
| delete | Target contract must exist | Present | Present | ContractServiceImpl.java |
| delete | Prevent deletion when tickets reference contract | Present | Present | ContractServiceImpl.java, TicketRepository.java |
| list | Restrict callers without general viewing permission to their own customer's contracts | Present | Present | ContractServiceImpl.java |
| create, update, delete | Require corresponding contract-management authority | Present | Present | ContractController.java, ApiSecurity.java |

## TicketServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| create, update | Title required, maximum 150 characters | Present | Present | TicketRequest.java, TicketMapper.java |
| create, update | Description required, maximum 4,000 characters | Present | Present | TicketRequest.java, TicketMapper.java |
| create, update | Priority must be valid and non-null | Partial | Present | V9 priority check |
| create, update | Category reference must exist | Present | Present | TicketRequest.java, TicketServiceImpl.java |
| create, update | Effective customer reference must exist | Present | Present | TicketServiceImpl.java, ServiceSupport.java |
| create, update | Customer-linked callers must use their own customer ID | Present | Present | TicketServiceImpl.java |
| create, update | Apply caller overrides before checking overridden references | Partial | Present | TicketServiceImpl.edit resolves effective references before validating IDs |
| create, update | Optional contract must exist | Present | Present | TicketServiceImpl.java, ContractRepository.java |
| create, update | Contract must belong to effective customer | Partial | Present | TicketServiceImpl.edit and V9 composite foreign key |
| create, update, assign | Assignee must exist, be active and have a non-CUSTOMER role when assigned | Partial | Present | UserRepository.lockById in all assignment paths |
| create, update | Prevent changing assignee without assignment permission | Present | Present | TicketServiceImpl.java, TicketMapper.java |
| create | Creator must be the authenticated, existing user | Present | Present | TicketServiceImpl.java |
| create | Generated ticket code must be unique and fit database length | Present | Present | TicketServiceImpl.java, TicketRepository.java |
| create | Start OPEN when unassigned, otherwise IN_PROGRESS | Present | Present | TicketServiceImpl.java |
| create | Creation and modification timestamps must be initialized consistently | Partial | Present | Ticket.onCreate and TicketServiceImpl.touch with V9 timestamp check |
| update | Preserve creator, creation date, status and ticket code | Present | Present | TicketServiceImpl.java, TicketMapper.java, Ticket.java |
| create, update, assign, changeStatus, addComment | Reject fractional IDs, numeric enums and incorrect JSON types | Missing | Present | JacksonConfig for ticket writes |
| update, delete, assign, changeStatus, addComment | Ticket must exist and be visible to caller | Present | Present | TicketServiceImpl.java |
| update, delete, assign, changeStatus, addComment | Lock ticket during write operations | Present | Present | TicketServiceImpl.java, TicketRepository.java |
| all mutations | Require independently appropriate endpoint authority | Present | Present | TicketController.java, ApiSecurity.java |
| create, changeStatus, assign | Persist only supported ticket status values | Partial | Present | V9 ticket status check |
| changeStatus | Reject absent or null requested status | Present | Present | StatusChangeRequest.java, TicketController.java |
| changeStatus | Validate transition against current persisted status while locked | Present | Present | TicketServiceImpl.java, TicketRepository.java |
| changeStatus | Reject same-status transitions | Present | Present | TicketServiceImpl.java |
| assign | Move OPEN to IN_PROGRESS when assigning a user | Present | Present | TicketServiceImpl.java |
| assign | Null unassigns and preserves current status | Present | Present | AssignRequest.java, TicketServiceImpl.java |
| update, assign, changeStatus, addComment | Advance ticket modification timestamp | Present | Present | TicketServiceImpl.java |
| addComment | Body required, trimmed, nonblank and maximum 4,000 characters | Present | Present | CommentRequest.java, TicketController.java, TicketServiceImpl.java |
| addComment | Internal flag required and non-null | Present | Present | CommentRequest.java, TicketComment.java |
| addComment | Internal notes require special permission on JSON and multipart paths | Present | Present | TicketController.java, TicketServiceImpl.java |
| addComment | Comment must reference its existing ticket and authenticated author | Present | Present | TicketServiceImpl.java |
| addComment | Snapshot author name and role and require both values | Present | Present | TicketServiceImpl.java |
| addComment | Maximum five files and 10 MB per file | Present | Present | TicketServiceImpl.java |
| addComment | Validate every attachment filename and enforce maximum length | Present | Present | TicketServiceImpl.java |
| addComment | Attachment metadata must reference a comment and have a unique non-null storage key | Present | Present | CommentAttachmentRepository.java |
| addComment | Stored attachment size must remain within permitted bounds | Partial | Present | V9 file size check |
| addComment | Roll back comment and newly stored attachments when any file fails | Present | Present | TicketServiceImpl.java, AttachmentStorage.java |
| get, download | Hide internal comments and their attachments from unauthorized callers | Present | Present | TicketServiceImpl.java, CommentAttachmentRepository.java |
| download | Verify attachment belongs to requested visible ticket and stored file exists | Present | Present | TicketServiceImpl.java, CommentAttachmentRepository.java, AttachmentStorage.java |
| delete | Remove dependent comments and attachment metadata consistently | Present | Present | TicketServiceImpl.java, Ticket.java |
| delete | Remove stored attachment files only after successful transaction commit | Partial | Present | V12 transactional trigger and AttachmentMaintenance.drain |

## PermissionServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| updateRole | Role must exist and match the case-sensitive role enum | Partial | Present | Role.valueOf and V10 role check |
| updateRole, updateUser | Accept only recognized permission keys for persistence | Partial | Present | V10 catalogue and references, compared to PermissionKey.values() |
| updateRole, updateUser | Remove duplicate permission entries | Present | Present | PermissionServiceImpl.java |
| updateRole, updateUser | Treat omitted or null arrays as empty according to API contract | Present | Present | PermissionServiceImpl.java |
| updateRole, updateUser | Reject malformed permission array element types before replacement | Missing | Present | Typed string lists, null item rejection and JacksonConfig before sanitization |
| updateRole | ADMIN must retain all four protected permission-management keys | Present | Present | PermissionServiceImpl.java |
| updateUser | Target user must exist | Present | Present | PermissionServiceImpl.java, ServiceSupport.java |
| updateUser | Prevent revocation of protected administrator permissions | Present | Present | PermissionServiceImpl.java |
| updateUser | Keep grants outside defaults and revocations inside defaults | Present | Present | PermissionServiceImpl.java |
| updateUser | Prevent contradictory grant and revoke records for the same user and key | Present | Present | PermissionServiceImpl.java |
| updateUser | Remove old overrides when replacement result is empty | Present | Present | PermissionServiceImpl.java |
| updateUser | Override type must be GRANTED or REVOKED | Partial | Present | V10 override type check |
| updateRole, updateUser | Bulk replacement must be atomic, without partially saved sets | Present | Present | PermissionServiceImpl.java |
| updateUser | Permission normalization must use a stable target user role throughout the transaction | Partial | Present | PermissionServiceImpl.updateUser locks the target user before permission tables |
| getUser | Calculate effective permissions from defaults, grants and revocations, preserving ADMIN protections | Present | Present | PermissionServiceImpl.java |
| updateRole, updateUser | Require permissions.edit authority | Present | Present | PermissionController.java, ApiSecurity.java |

## AuthServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| login | Username and password required and nonblank | Present | Present | LoginRequest.java, AuthController.java |
| login | Reject incorrect JSON types for username and password | Missing | Present | JacksonConfig and LoginRequest |
| login | Trim username and resolve it case-insensitively | Present | Present | AuthServiceImpl.java, UserRepository.java |
| login | Verify supplied password using configured encoder | Present | Present | AuthServiceImpl.java, ApiSecurity.java |
| login | Reject disabled accounts | Present | Present | ApiSecurity.java, AuthServiceImpl.java |
| login | Token identity must belong to the same account whose credentials were authenticated | Partial | Present | LoginPrincipal ID and version rechecked under lock in AuthServiceImpl |
| login, resolvePrincipal | Token signature, expiration and principal ID must be validated | Present | Present | AuthServiceImpl.java, ApiSecurity.java |
| resolvePrincipal | Referenced user must still exist and be active | Present | Present | AuthServiceImpl.java, ApiSecurity.java |
| resolvePrincipal, me | Reload current role, customer identity and effective permissions | Present | Present | AuthServiceImpl.java, PermissionServiceImpl.java, ApiSecurity.java |

## DashboardServiceImpl

| Method | Rule | Previous | Current | Enforcement |
|---|---|---|---|---|
| stats | Count only tickets visible to the caller | Present | Present | DashboardServiceImpl.java, TicketServiceImpl.java |
| stats | Exclude CLOSED tickets from unassigned and assigned-to-me counts | Present | Present | DashboardServiceImpl.java |
| stats | Include RESOLVED and CLOSED in resolved counts and initialize zero buckets | Present | Present | DashboardServiceImpl.java |
| stats | Expose active customer and contract counts only with corresponding permissions | Present | Present | DashboardServiceImpl.java |
| expertWorkloads | Require manager or administrator role and all documented viewing authorities | Present | Present | ApiSecurity.java, DashboardController.java |
| expertWorkloads | Include only expert assignments with supported active workflow statuses | Present | Present | DashboardServiceImpl.java, TicketRepository.java |
| expertWorkloads | Include inactive experts and experts with zero assignments | Present | Present | DashboardServiceImpl.java, UserRepository.java |
| expertWorkloads | Use a consistent snapshot while reading experts and assignments | Present | Present | DashboardServiceImpl.java |
