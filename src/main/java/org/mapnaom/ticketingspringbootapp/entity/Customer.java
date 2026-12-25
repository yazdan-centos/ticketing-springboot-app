package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

// java
@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "customers")
public class Customer {

    public Customer() {
    }

    public Customer(String name, String contactName, String phone, String email, String address,
            boolean active, Instant createdAt) {
        this.name = name;
        this.contactName = contactName;
        this.phone = phone;
        this.email = email;
        this.address = address;
        this.active = active;
        this.createdAt = createdAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @jakarta.persistence.Version
    private long version;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 100)
    private String contactName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, length = 100)
    private String email;

    @Column(columnDefinition = "TEXT")          // nullable — address: string | null
    private String address;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "customer")
    private Set<User> users = new HashSet<>();

    @OneToMany(mappedBy = "customer")
    private Set<Contract> contracts = new HashSet<>();

    @OneToMany(mappedBy = "customer")
    private Set<Ticket> tickets = new HashSet<>();

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = Instant.now();
    }
}
