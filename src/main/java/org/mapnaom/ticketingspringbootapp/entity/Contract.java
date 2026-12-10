package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;
import org.mapnaom.ticketingspringbootapp.enums.ContractStatus;
import org.mapnaom.ticketingspringbootapp.enums.SlaLevel;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;





        /*
 Source of Truth
The complete domain model is derived from these verified files:
        - **`domain.ts`** (123 lines) — all entity interfaces, enums, and the `TICKET_TRANSITIONS` state machine
- **`dto.ts`** (154 lines) — all request DTOs, filters, and pagination conventions
- **`permissions.ts`** (32 lines) — the 15 permission keys and module structure
- **`seed.ts`** (137 lines) — demo records, role→permission maps, and FK relationships
- **`db.ts`** (71 lines) — the `UserRecord` (adds `password`), `ContractRecord`, `TicketRecord`, and `UserOverride` shapes
- **`crud.ts`** (44 lines) — Spring-style REST conventions (`GET/POST /x`, `GET/PUT/DELETE /x/{id}`)
 1. Enums
 > `TicketStatus` is governed by the `TICKET_TRANSITIONS` state machine (domain.ts lines 27–33) — enforce allowed transitions in the service layer, not as a DB constraint.
2. `User` Entity
 > `customerName` (denormalized in the `User` interface) is **not** persisted — resolve via `customer.getName()` in the mapper/DTO. `password` is present on the server-side `UserRecord` (db.ts) but **never** exposed on the API `User` DTO.// 3. `Customer` Entity
4. `Contract` Entity
  > `customerName` (denormalized in `Contract` interface) is derived from `customer.getName()`. `LocalDate` (not `Instant`) because `startDate`/`endDate` are `IsoDate` (date-only), per domain.ts.
5. `Category` Entity
  > **Note:** `Category` has **no `createdAt`** in domain.ts — only `id`, `name`, `description`, `active`. I omitted it to stay faithful to the interface. Add it if you want audit parity with other entities.
6. `Ticket` Entity
  > The `Ticket` API DTO denormalizes `categoryName`, `customerName`, `contractCode`, `assigneeName`, `createdByName` — all resolved in the mapper from the related entities, not stored as columns.
7. `TicketComment` Entity
  > `authorName` and `authorRole` are derived from `author` at DTO-mapping time, not persisted.
8. `RolePermission` Entity
  > Mirrors `rolePermissions: Record<Role, PermissionKey[]>` in db.ts / `RolePermissionsDto` in dto.ts. The 15 valid keys are enumerated in permissions.ts.
9. `UserPermissionOverride` Entity
         Relationship & Cardinality Summary

| Parent | Child | JPA Mapping | FK Column | Nullable |
        ||||||
        | `Customer` | `User` | `@OneToMany` / `@ManyToOne` | `users.customer_id` | Yes (only CUSTOMER role) |
        | `Customer` | `Contract` | `@OneToMany` / `@ManyToOne` | `contracts.customer_id` | **No** |
        | `Customer` | `Ticket` | `@OneToMany` / `@ManyToOne` | `tickets.customer_id` | **No** |
        | `Contract` | `Ticket` | `@OneToMany` / `@ManyToOne` | `tickets.contract_id` | Yes |
        | `Category` | `Ticket` | `@OneToMany` / `@ManyToOne` | `tickets.category_id` | **No** |
        | `User` (assignee) | `Ticket` | `@OneToMany` / `@ManyToOne` | `tickets.assignee_id` | Yes |
        | `User` (createdBy) | `Ticket` | `@OneToMany` / `@ManyToOne` | `tickets.created_by_id` | **No**, immutable |
        | `Ticket` | `TicketComment` | `@OneToMany` (cascade ALL, orphanRemoval) | `ticket_comments.ticket_id` | **No** |
        | `User` (author) | `TicketComment` | `@OneToMany` / `@ManyToOne` | `ticket_comments.author_id` | **No**, immutable |
        | `User` | `UserPermissionOverride` | `@OneToMany` (cascade ALL) / `@ManyToOne` | `user_permission_overrides.user_id` | **No** |

*/
         
@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "contracts", uniqueConstraints = @UniqueConstraint(columnNames = "code"))
public class Contract {

    public Contract() {
    }

    public Contract(String code, String title, Customer customer, LocalDate startDate,
            LocalDate endDate, SlaLevel sla, ContractStatus status,
            Instant createdAt) {
        this.code = code;
        this.title = title;
        this.customer = customer;
        this.startDate = startDate;
        this.endDate = endDate;
        this.sla = sla;
        this.status = status;
        this.createdAt = createdAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 200)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(nullable = false)
    private LocalDate startDate;               // IsoDate → yyyy-MM-dd

    @Column(nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SlaLevel sla;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ContractStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "contract")
    private Set<Ticket> tickets = new HashSet<>();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = Instant.now();
    }
}




     
