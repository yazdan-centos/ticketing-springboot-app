package org.mapnaom.ticketingspringbootapp.domain;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "tickets")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
public class Ticket extends Audited {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ToString.Include
    private Long id;
    @Version
    private Long version;
    private String title;
    private String description;
    @Enumerated(EnumType.STRING)
    private TicketStatus status;
    @Enumerated(EnumType.STRING)
    private Priority priority;
    private Long customerId;
    private Long categoryId;
    private Long contractId;
    @ManyToOne(fetch = FetchType.LAZY)
    private User assignee;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User author;

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Ticket entity && id != null && id.equals(entity.getId()));
    }

    @Override
    public int hashCode() {
        return Ticket.class.hashCode();
    }
}
