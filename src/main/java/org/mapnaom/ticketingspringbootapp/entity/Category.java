package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;

import java.util.HashSet;
import java.util.Set;

// java
@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "categories", uniqueConstraints = @UniqueConstraint(columnNames = "name"))
public class Category {

    public Category() {
    }

    public Category(String name, String description, boolean active) {
        this.name = name;
        this.description = description;
        this.active = active;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @jakarta.persistence.Version
    private long version;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(columnDefinition = "TEXT")          // nullable — description: string | null
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "category")
    private Set<Ticket> tickets = new HashSet<>();
}
