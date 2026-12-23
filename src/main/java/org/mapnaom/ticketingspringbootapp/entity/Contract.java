package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;
import org.mapnaom.ticketingspringbootapp.enums.ContractStatus;
import org.mapnaom.ticketingspringbootapp.enums.SlaLevel;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

         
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

    @Column(name = "scan_filename")
    private String scanFilename;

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




     
