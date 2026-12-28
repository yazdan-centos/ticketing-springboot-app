package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;
import org.mapnaom.ticketingspringbootapp.enums.ChatWaitingState;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketPriority;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

// java
@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "tickets", uniqueConstraints = @UniqueConstraint(columnNames = "code"))
public class Ticket {

    public Ticket() {
    }

    public Ticket(String code, String title, String description, TicketStatus status,
            TicketPriority priority, Category category, Customer customer,
            Contract contract, User assignee, User createdBy, Instant createdAt,
            Instant updatedAt) {
        this.code = code;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.category = category;
        this.customer = customer;
        this.contract = contract;
        this.assignee = assignee;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TicketStatus status = TicketStatus.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketPriority priority = TicketPriority.MEDIUM;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id")           // nullable
    private Contract contract;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")           // nullable
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id", nullable = false, updatable = false)
    private User createdBy;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @OneToMany(mappedBy = "ticket", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<TicketComment> comments = new HashSet<>();

    /**
     * Derived from the latest public chat message. Waiting states never live in
     * the ticket lifecycle status column.
     */
    @Transient
    public ChatWaitingState getChatWaitingState() {
        return comments.stream()
                .filter(comment -> !comment.isInternal())
                .max(Comparator
                        .comparing(TicketComment::getCreatedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(TicketComment::getId, Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(comment -> comment.getAuthorRole() == Role.CUSTOMER
                        ? ChatWaitingState.WAITING_SUPPORT
                        : ChatWaitingState.WAITING_CUSTOMER)
                .orElse(ChatWaitingState.NONE);
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = this.createdAt;
    }

}
