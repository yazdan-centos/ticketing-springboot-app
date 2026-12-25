package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;
import org.mapnaom.ticketingspringbootapp.enums.Role;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

// java
@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(columnNames = "username"),
        @UniqueConstraint(columnNames = "email")
})
public class User {

    public User() {
    }

    public User(String username, String password, String fullName, Role role, Customer customer,
            String phone, boolean active, String email, Instant createdAt) {
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.role = role;
        this.customer = customer;
        this.phone = phone;
        this.active = active;
        this.email = email;
        this.createdAt = createdAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @jakarta.persistence.Version
    private long version;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(length = 20)                       // nullable — phone: string | null
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private String password;                   // hashed; present on UserRecord (db.ts)

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")          // nullable; set only when role = CUSTOMER
    private Customer customer;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    // - Inverse sides (read-only convenience) -
    @OneToMany(mappedBy = "assignee")
    private Set<Ticket> assignedTickets = new HashSet<>();

    @OneToMany(mappedBy = "createdBy")
    private Set<Ticket> createdTickets = new HashSet<>();

    @OneToMany(mappedBy = "author")
    private Set<TicketComment> comments = new HashSet<>();

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<UserPermissionOverride> permissionOverrides = new HashSet<>();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = Instant.now();
    }
}
