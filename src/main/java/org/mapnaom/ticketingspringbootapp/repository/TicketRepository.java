package org.mapnaom.ticketingspringbootapp.repository;

import org.mapnaom.ticketingspringbootapp.domain.Ticket;
import org.springframework.data.jpa.repository.*;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {
}
