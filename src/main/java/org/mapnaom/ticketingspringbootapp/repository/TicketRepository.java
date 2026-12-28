package org.mapnaom.ticketingspringbootapp.repository;

import org.mapnaom.ticketingspringbootapp.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.mapnaom.ticketingspringbootapp.enums.Role;
import org.mapnaom.ticketingspringbootapp.enums.TicketStatus;
import java.util.Collection;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    @EntityGraph(attributePaths = {"category", "customer", "contract", "assignee", "createdBy"})
    List<Ticket> findByAssigneeRoleAndStatusInOrderByUpdatedAtDescIdDesc(Role role, Collection<TicketStatus> statuses);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select t from Ticket t where t.id = :id")
    java.util.Optional<Ticket> lockById(long id);

    boolean existsByContractId(long id);
    boolean existsByCustomerId(long id);
    boolean existsByCategoryId(long id);
    boolean existsByCreatedByIdOrAssigneeId(long creatorId, long assigneeId);
    boolean existsByCode(String code);

    @org.springframework.data.jpa.repository.Query("""
            select t.id from Ticket t
            where t.status = :status and t.resolvedAt is not null and t.resolvedAt <= :cutoff
            order by t.id
            """)
    List<Long> findIdsForAutoClose(TicketStatus status, java.time.Instant cutoff);
}
