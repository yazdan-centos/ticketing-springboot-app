package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;
import org.mapnaom.ticketingspringbootapp.enums.Role;

// java
@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "role_permissions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"role", "permission_key"}))
public class RolePermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "permission_key", nullable = false, length = 50)
    private String permissionKey;               // e.g. "tickets.viewAll", "tickets.internalNotes"
}
