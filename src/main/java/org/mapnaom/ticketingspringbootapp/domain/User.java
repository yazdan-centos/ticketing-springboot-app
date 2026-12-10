package org.mapnaom.ticketingspringbootapp.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "app_users")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
public class User extends Audited {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ToString.Include
    private Long id;
    @Version
    private Long version;
    private String username;
    private String passwordHash;
    private String fullName;
    private String email;
    private String phone;
    @Enumerated(EnumType.STRING)
    private Role role;
    private boolean active;
    private Long customerId;

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof User entity && id != null && id.equals(entity.getId()));
    }

    @Override
    public int hashCode() {
        return User.class.hashCode();
    }
}
