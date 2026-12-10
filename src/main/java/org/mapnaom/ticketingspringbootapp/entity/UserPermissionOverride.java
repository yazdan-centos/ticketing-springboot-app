package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;
import org.mapnaom.ticketingspringbootapp.enums.OverrideType;

@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "user_permission_overrides",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "permission_key"}))
public class UserPermissionOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "permission_key", nullable = false, length = 50)
    private String permissionKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OverrideType type;                  // GRANTED or REVOKED
}
