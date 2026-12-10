package org.mapnaom.ticketingspringbootapp.entity;

import jakarta.persistence.*;

import java.time.Instant;

// java
@lombok.Getter
@lombok.Setter
@Entity
@Table(name = "ticket_comments")
public class TicketComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private User author;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    private String authorName;

    @Enumerated(EnumType.STRING)
    private org.mapnaom.ticketingspringbootapp.enums.Role authorRole;

    @Column(nullable = false)
    private boolean internal = false;           // internal notes → tickets.internalNotes permission

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = Instant.now();
    }
}
